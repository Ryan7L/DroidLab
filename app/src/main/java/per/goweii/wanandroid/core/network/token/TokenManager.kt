package per.goweii.wanandroid.core.network.token

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.storage.SharedPrefsHelper
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 通用加密 Token 管理器。
 *
 * 支持多个 API 的 Token 统一管理，通过 `name` 命名空间隔离：
 * - 磁盘存储：基于 Android Keystore（AES-256-GCM）加密后写入 [SharedPrefsHelper]，零废弃库依赖；
 * - 内存缓存：命中内存时 O(1) 返回，避免拦截器在每次请求中重复触发 Keystore 加解密；
 * - 并发控制：每个命名空间独立 [Mutex]，防止并发请求重复触发远程获取；
 * - 异常容错：遇到 OEM Keystore 重置或密文损坏时自动清理失效条目并返回 null，允许上层重新获取。
 *
 * 示例：
 * ```kotlin
 * val tokenManager = TokenManager(context)
 * tokenManager.registerFetcher("poetry") { poetryApi.getToken().data }
 * val token = tokenManager.getOrFetchToken("poetry")
 * ```
 */
class TokenManager(context: Context) {

    private val prefs = SharedPrefsHelper(context.applicationContext, PREFS_NAME)

    /** 内存缓存，避免高频请求反复触发 Keystore 解密 */
    private val memoryCache = ConcurrentHashMap<String, String>()

    /** 每个命名空间的并发锁，防止同一 Token 被并发重复获取 */
    private val mutexMap = ConcurrentHashMap<String, Mutex>()

    /** 远程 Token 获取器注册表 */
    private val fetchers = ConcurrentHashMap<String, suspend () -> String?>()

    private val cryptoLock = Any()

    /**
     * 注册 Token 远程获取器。
     */
    fun registerFetcher(name: String, fetcher: suspend () -> String?) {
        fetchers[name] = fetcher
    }

    /**
     * 获取本地 Token（优先读内存缓存，未命中则从加密存储解密；不存在或损坏时返回 null）。
     */
    fun getToken(name: String): String? {
        memoryCache[name]?.let { return it }

        val encryptedToken = prefs.getStringOrNull(preferenceKeyFor(name)) ?: return null
        val plainToken = decrypt(encryptedToken)
        if (plainToken == null) {
            // 密钥重置或密文损坏时自动清理，避免后续反复报错
            prefs.remove(preferenceKeyFor(name))
            return null
        }
        memoryCache[name] = plainToken
        return plainToken
    }

    /**
     * 保存 Token 到内存缓存并加密持久化。
     */
    fun saveToken(name: String, token: String) {
        memoryCache[name] = token
        val encryptedToken = encrypt(token)
        if (encryptedToken != null) {
            prefs.putString(preferenceKeyFor(name), encryptedToken)
        }
    }

    /**
     * 获取 Token：本地有则直接返回，无则通过已注册的 fetcher 远程获取并加密持久化。
     *
     * @throws IllegalStateException 未注册对应 fetcher 且本地无缓存时抛出
     */
    suspend fun getOrFetchToken(name: String): String? {
        getToken(name)?.let { return it }
        val mutex = mutexMap.getOrPut(name) { Mutex() }
        return mutex.withLock {
            // 双重检查：持锁前可能已有并发协程完成远程拉取
            getToken(name) ?: run {
                val fetcher = fetchers[name]
                    ?: throw IllegalStateException("No fetcher registered for token '$name'")
                val token = fetcher()
                token?.let { saveToken(name, it) }
                token
            }
        }
    }

    /**
     * 清除指定命名空间的 Token。
     */
    fun clearToken(name: String) {
        memoryCache.remove(name)
        prefs.remove(preferenceKeyFor(name))
    }

    /**
     * 清除全部 Token。
     */
    fun clearAll() {
        memoryCache.clear()
        prefs.clear()
    }

    private fun preferenceKeyFor(name: String): String = "$KEY_PREFIX$name"

    /**
     * 密文格式：`v1:` + Base64(12 字节随机 IV || AES-GCM 密文与认证标签)。
     */
    private fun encrypt(plainText: String): String? = synchronized(cryptoLock) {
        runCatching {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val ivAndCiphertext = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, ivAndCiphertext, 0, iv.size)
            System.arraycopy(cipherBytes, 0, ivAndCiphertext, iv.size, cipherBytes.size)
            CIPHER_VERSION_PREFIX + Base64.encodeToString(ivAndCiphertext, Base64.NO_WRAP)
        }.onFailure { throwable ->
            AppLogger.w("Token 加密持久化失败（仍保留内存缓存）", throwable, tag = TAG)
        }.getOrNull()
    }

    private fun decrypt(encoded: String): String? = synchronized(cryptoLock) {
        if (!encoded.startsWith(CIPHER_VERSION_PREFIX)) return null
        return runCatching {
            val ivAndCiphertext = Base64.decode(
                encoded.removePrefix(CIPHER_VERSION_PREFIX),
                Base64.NO_WRAP,
            )
            if (ivAndCiphertext.size <= GCM_IV_LENGTH_BYTES) return null

            val iv = ivAndCiphertext.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val cipherBytes = ivAndCiphertext.copyOfRange(GCM_IV_LENGTH_BYTES, ivAndCiphertext.size)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateSecretKey(),
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
            )
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.onFailure { throwable ->
            AppLogger.w("Token 解密失败，可能发生 Keystore 重置", throwable, tag = TAG)
        }.getOrNull()
    }

    @Throws(GeneralSecurityException::class)
    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existingKey = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existingKey != null) return existingKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val keyGenSpec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(keyGenSpec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val TAG = "TokenManager"
        private const val PREFS_NAME = "wanandroid_token_prefs"
        private const val KEY_PREFIX = "token_"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "wanandroid_token_aes_key_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val CIPHER_VERSION_PREFIX = "v1:"
    }
}
