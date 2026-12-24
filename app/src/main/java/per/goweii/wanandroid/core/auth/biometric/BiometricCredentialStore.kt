package per.goweii.wanandroid.core.auth.biometric

import android.content.Context
import android.util.Base64
import per.goweii.wanandroid.core.storage.SharedPrefsHelper

/**
 * 持久化存储的加密生物识别凭证记录。
 *
 * @param username 绑定的登录用户名（用于界面展示提示，不加密）
 * @param iv AES-GCM 初始化向量原始字节
 * @param ciphertext 经 Keystore AES-256-GCM 加密后的凭证密文字节
 */
data class StoredBiometricRecord(
    val username: String,
    val iv: ByteArray,
    val ciphertext: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StoredBiometricRecord) return false
        return username == other.username &&
            iv.contentEquals(other.iv) &&
            ciphertext.contentEquals(other.ciphertext)
    }

    override fun hashCode(): Int {
        var result = username.hashCode()
        result = 31 * result + iv.contentHashCode()
        result = 31 * result + ciphertext.contentHashCode()
        return result
    }
}

/**
 * 生物识别加密凭证存储接口（仅落盘密文 + IV + 绑定用户名）。
 */
interface BiometricCredentialStore {
    /** 仅当用户名、IV 与密文三项均存在且非空白时返回 `true`。 */
    fun hasCredentials(): Boolean

    /** 返回已绑定凭证的用户名；未完整保存凭证时返回 `null`。 */
    fun getBoundUsername(): String?

    /** 读取并解码本地加密凭证；若任意字段缺失或 Base64 损坏则自动清理并返回 `null`。 */
    fun load(): StoredBiometricRecord?

    /** 将加密后的凭证负载与用户名覆盖写入本地存储。 */
    fun save(username: String, payload: EncryptedBiometricPayload)

    /** 清空所有本地生物识别凭证记录。 */
    fun clear()
}

/**
 * 基于 [SharedPrefsHelper] 的加密凭证持久化实现。
 */
class SharedPrefsBiometricCredentialStore(
    context: Context,
    prefsName: String = PREFS_NAME,
) : BiometricCredentialStore {

    private val prefs = SharedPrefsHelper(context.applicationContext, prefsName)

    override fun hasCredentials(): Boolean =
        !prefs.getStringOrNull(KEY_CIPHERTEXT).isNullOrBlank() &&
            !prefs.getStringOrNull(KEY_IV).isNullOrBlank() &&
            !prefs.getStringOrNull(KEY_USERNAME).isNullOrBlank()

    override fun getBoundUsername(): String? =
        if (hasCredentials()) prefs.getStringOrNull(KEY_USERNAME) else null

    override fun load(): StoredBiometricRecord? {
        val username = prefs.getStringOrNull(KEY_USERNAME)?.takeIf { it.isNotBlank() } ?: return null
        val encodedIv = prefs.getStringOrNull(KEY_IV)?.takeIf { it.isNotBlank() } ?: return null
        val encodedCiphertext = prefs.getStringOrNull(KEY_CIPHERTEXT)?.takeIf { it.isNotBlank() } ?: return null

        return runCatching {
            StoredBiometricRecord(
                username = username,
                iv = Base64.decode(encodedIv, Base64.NO_WRAP),
                ciphertext = Base64.decode(encodedCiphertext, Base64.NO_WRAP),
            )
        }.onFailure {
            // Base64 损坏时直接清空，避免后续登录反复触发解密异常
            clear()
        }.getOrNull()
    }

    override fun save(username: String, payload: EncryptedBiometricPayload) {
        prefs.edit {
            putString(KEY_USERNAME, username)
            putString(KEY_IV, Base64.encodeToString(payload.iv, Base64.NO_WRAP))
            putString(KEY_CIPHERTEXT, Base64.encodeToString(payload.ciphertext, Base64.NO_WRAP))
        }
    }

    override fun clear() {
        prefs.clear()
    }

    companion object {
        private const val PREFS_NAME = "wanandroid_biometric_vault_prefs"
        private const val KEY_USERNAME = "biometric_bound_username"
        private const val KEY_IV = "biometric_cipher_iv"
        private const val KEY_CIPHERTEXT = "biometric_cipher_data"
    }
}
