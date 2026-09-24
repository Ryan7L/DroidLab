package com.ryan.wanandroid.common.utils.biometric

import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import com.ryan.wanandroid.R
import javax.crypto.Cipher

/**
 * 生物识别认证封装类。
 *
 * 用法：
 * - [authForEncode] 用于「开启快捷登录」，生成加密 Cipher，将登录信息加密后保存。
 * - [authForDecode] 用于「使用快捷登录」，生成解密 Cipher，解密已保存的登录信息。
 *
 * 密钥失效处理：
 * 用户在系统设置中新增/删除指纹或人脸后，Android Keystore 会将密钥标记为永久失效，
 * Cipher 初始化时会抛出 [KeyPermanentlyInvalidatedException]。
 * 此时会触发 [onKeyPermanentlyInvalidated]，调用方应清除本地保存的加密登录信息，
 * 并引导用户重新开启快捷登录（而不是让异常直接向上抛出导致崩溃）。
 */
class BiometricHelper(
    private val activity: FragmentActivity,
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) {
    companion object {
        private const val DEFAULT_KEY_ALIAS = "keyForLogin"
        
        /** Cipher 初始化失败（含密钥失效兜底）时使用的错误码，与系统 [BiometricPrompt] 错误码区分 */
        const val ERROR_CIPHER_INIT_FAILED = -1000
    }
    
    private val biometricPrompt = BiometricPrompt(activity, AuthCallback())
    
    var onAuthSuccess: ((cipher: Cipher) -> Unit)? = null
    var onAuthFailure: (() -> Unit)? = null
    var onAuthError: ((errorCode: Int, errString: CharSequence) -> Unit)? = null
    
    /**
     * 密钥被系统标记为永久失效时回调（通常因为用户变更了指纹/人脸录入）。
     * 调用方应清除已保存的加密登录信息，并提示用户重新开启快捷登录。
     */
    var onKeyPermanentlyInvalidated: (() -> Unit)? = null
    
    /** 判断设备是否支持生物识别认证，判断标准需与 [authenticate] 中的认证器强度保持一致 */
    fun canAuth(): Boolean {
        val biometricManager = BiometricManager.from(activity)
        val canAuthenticate =
            biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        return canAuthenticate == BiometricManager.BIOMETRIC_SUCCESS
    }
    
    fun authForEncode(
        title: String = activity.getString(R.string.turn_on_biometric_authentication_to_sign_in),
        cancelBtn: String = activity.getString(R.string.cancel)
    ) {
        val cipher = obtainCipher { CipherUtils.getEncryptCipher(keyAlias) } ?: return
        authenticate(cipher, title, cancelBtn)
    }
    
    fun authForDecode(
        iv: ByteArray,
        title: String = activity.getString(R.string.sign_in_with_biometric_authentication),
        cancelBtn: String = activity.getString(R.string.cancel)
    ) {
        val cipher = obtainCipher { CipherUtils.getDecryptCipher(keyAlias, iv) } ?: return
        authenticate(cipher, title, cancelBtn)
    }
    
    /** 主动取消当前认证流程（例如页面提前退出时调用，避免回调在页面销毁后触发） */
    fun cancelAuthentication() {
        biometricPrompt.cancelAuthentication()
    }
    
    /**
     * 统一封装 Cipher 初始化过程中的异常处理，避免每个入口重复写 try-catch。
     * 密钥永久失效走专用回调；其余异常统一走 [onAuthError]，避免崩溃。
     */
    private inline fun obtainCipher(block: () -> Cipher): Cipher? {
        return try {
            block()
        } catch (e: KeyPermanentlyInvalidatedException) {
            onKeyPermanentlyInvalidated?.invoke()
            null
        } catch (e: Exception) {
            onAuthError?.invoke(ERROR_CIPHER_INIT_FAILED, e.message ?: "cipher init failed")
            null
        }
    }
    
    private fun authenticate(cipher: Cipher, title: String, cancelBtn: String) {
        val promptInfo = BiometricPrompt.PromptInfo.Builder().apply {
            setTitle(title)
            setNegativeButtonText(cancelBtn)
            setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            setConfirmationRequired(false)
        }.build()
        biometricPrompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
    }
    
    private inner class AuthCallback : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            super.onAuthenticationSucceeded(result)
            val cipher = result.cryptoObject?.cipher
            if (cipher == null) {
                // 理论上不应发生（CryptoObject 构造时已传入 cipher），防御性处理避免崩溃
                onAuthError?.invoke(ERROR_CIPHER_INIT_FAILED, "cipher is null")
                return
            }
            onAuthSuccess?.invoke(cipher)
        }
        
        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            super.onAuthenticationError(errorCode, errString)
            onAuthError?.invoke(errorCode, errString)
        }
        
        override fun onAuthenticationFailed() {
            super.onAuthenticationFailed()
            onAuthFailure?.invoke()
        }
    }
}