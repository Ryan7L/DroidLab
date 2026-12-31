package per.goweii.wanandroid.core.auth.biometric

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import per.goweii.wanandroid.core.auth.BiometricAuthException
import per.goweii.wanandroid.core.auth.BiometricFailureReason
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 生物识别加密负载（AES-GCM 原始 IV 字节与密文字节，落盘时由 [BiometricCredentialStore] 负责 Base64 编码）。
 */
data class EncryptedBiometricPayload(
    val iv: ByteArray,
    val ciphertext: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EncryptedBiometricPayload) return false
        return iv.contentEquals(other.iv) && ciphertext.contentEquals(other.ciphertext)
    }
    
    override fun hashCode(): Int = 31 * iv.contentHashCode() + ciphertext.contentHashCode()
}

/**
 * 生物识别加解密引擎接口。
 *
 * 将 Keystore 密钥管理与 `Cipher` 生命周期抽象为接口，便于在 JVM / Robolectric 单元测试中替换为确定性实现。
 */
interface BiometricCryptoEngine {
    /**
     * 为“开启生物识别”准备加密模式的 [Cipher]（会重建或复用受生物识别保护的 Keystore 密钥）。
     */
    fun createEncryptCipher(): Cipher
    
    /**
     * 为“生物识别登录”准备解密模式的 [Cipher]。
     *
     * 若系统指纹变更导致密钥失效，抛出 [BiometricAuthException]（原因为 [BiometricFailureReason.KEY_INVALIDATED]）。
     */
    fun createDecryptCipher(iv: ByteArray): Cipher
    
    /** 使用经 `BiometricPrompt` 认证通过的 [cipher] 执行加密。 */
    fun encrypt(cipher: Cipher, plainText: String): EncryptedBiometricPayload
    
    /** 使用经 `BiometricPrompt` 认证通过的 [cipher] 执行解密。 */
    fun decrypt(cipher: Cipher, ciphertext: ByteArray): String
    
    /** 删除 Keystore 中的密钥（关闭生物识别或密钥失效时调用）。 */
    fun deleteKey()
}

/**
 * 基于 Android Keystore（AES-256-GCM + 强制每次强生物识别认证 + 指纹变更自动失效）的生产实现。
 */
class AndroidKeystoreBiometricCryptoEngine(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : BiometricCryptoEngine {
    
    override fun createEncryptCipher(): Cipher {
        val secretKey = getOrCreateSecretKey()
        return try {
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, secretKey)
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            // 若旧密钥因用户新增指纹而失效，开启流程允许重建新密钥
            deleteKey()
            val freshKey = generateSecretKey()
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, freshKey)
            }
        }
    }
    
    override fun createDecryptCipher(iv: ByteArray): Cipher {
        val secretKey = getExistingSecretKey()
            ?: throw BiometricAuthException(
                reason = BiometricFailureReason.KEY_INVALIDATED,
                displayMessage = "生物识别密钥不存在或已失效，请重新使用密码登录后开启",
            )
        return try {
            Cipher.getInstance(TRANSFORMATION).apply {
                // 使用与加密阶段一致的 128-bit GCM 认证标签长度与落盘 IV
                init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            }
        } catch (invalidatedException: KeyPermanentlyInvalidatedException) {
            deleteKey()
            throw BiometricAuthException(
                reason = BiometricFailureReason.KEY_INVALIDATED,
                displayMessage = "系统生物信息已变更，请重新使用密码登录后开启生物识别",
                cause = invalidatedException,
            )
        }
    }
    
    override fun encrypt(cipher: Cipher, plainText: String): EncryptedBiometricPayload {
        val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return EncryptedBiometricPayload(
            iv = cipher.iv.copyOf(),
            ciphertext = encryptedBytes,
        )
    }
    
    override fun decrypt(cipher: Cipher, ciphertext: ByteArray): String {
        val decryptedBytes = cipher.doFinal(ciphertext)
        return String(decryptedBytes, Charsets.UTF_8)
    }
    
    override fun deleteKey() {
        try {
            val keyStore = loadKeyStore()
            if (keyStore.containsAlias(keyAlias)) {
                keyStore.deleteEntry(keyAlias)
            }
        } catch (_: Exception) {
            // 删除密钥失败时静默忽略，避免阻断登出流程。
        }
    }
    
    private fun getOrCreateSecretKey(): SecretKey =
        getExistingSecretKey() ?: generateSecretKey()
    
    private fun getExistingSecretKey(): SecretKey? {
        val keyStore = loadKeyStore()
        return keyStore.getKey(keyAlias, null) as? SecretKey
    }
    
    private fun generateSecretKey(): SecretKey {
        val keyGenerator =
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val keySpecBuilder = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            // 绑定强生物特征认证，且系统新增/变更生物特征时令该密钥永久失效
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // timeout = 0 表示每次使用 CryptoObject 加解密都必须通过单次强生物特征认证
            keySpecBuilder.setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG,
            )
        } else {
            // API < 30 使用 -1 实现同样的「逐次加密操作必须认证」语义
            @Suppress("DEPRECATION")
            keySpecBuilder.setUserAuthenticationValidityDurationSeconds(-1)
        }
        
        keyGenerator.init(keySpecBuilder.build())
        return keyGenerator.generateKey()
    }
    
    private fun loadKeyStore(): KeyStore =
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    
    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "wanandroid_biometric_auth_aes_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_SIZE_BITS = 256
        private const val GCM_TAG_LENGTH_BITS = 128
    }
}
