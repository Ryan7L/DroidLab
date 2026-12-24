package per.goweii.wanandroid.core.auth.biometric

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import per.goweii.wanandroid.core.auth.BiometricFailureReason
import per.goweii.wanandroid.core.auth.BiometricPromptConfig
import per.goweii.wanandroid.core.auth.BiometricStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import javax.crypto.Cipher
import kotlin.coroutines.resume

/**
 * 生物识别单次认证结果。
 */
sealed interface BiometricPromptOutcome {
    /** 认证成功，返回由系统解锁后的 [Cipher] */
    data class Success(val cipher: Cipher) : BiometricPromptOutcome

    /** 认证未通过或取消 */
    data class Failure(
        val reason: BiometricFailureReason,
        val message: String,
    ) : BiometricPromptOutcome
}

/**
 * 生物识别系统交互适配层（封装 `BiometricManager` + `BiometricPrompt`）。
 */
interface BiometricAuthenticator {
    /** 检测当前设备强生物识别可用状态。 */
    fun checkStatus(): BiometricStatus

    /**
     * 拉起系统生物识别验证弹窗，并将传入的 [cipher] 绑定至 `BiometricPrompt.CryptoObject`。
     *
     * 协程取消时会自动调用 `BiometricPrompt.cancelAuthentication()`。
     */
    suspend fun authenticate(
        activity: FragmentActivity,
        config: BiometricPromptConfig,
        cipher: Cipher,
    ): BiometricPromptOutcome
}

/**
 * 基于 `androidx.biometric` 的生产实现（强制 `BIOMETRIC_STRONG` 级别以配合 Keystore `CryptoObject`）。
 */
class AndroidBiometricAuthenticator(
    context: Context,
) : BiometricAuthenticator {

    private val appContext = context.applicationContext

    override fun checkStatus(): BiometricStatus {
        val authCapability = BiometricManager.from(appContext)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        return when (authCapability) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricStatus.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricStatus.NO_HARDWARE
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricStatus.HARDWARE_UNAVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricStatus.NONE_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricStatus.SECURITY_UPDATE_REQUIRED
            else -> BiometricStatus.UNSUPPORTED
        }
    }

    override suspend fun authenticate(
        activity: FragmentActivity,
        config: BiometricPromptConfig,
        cipher: Cipher,
    ): BiometricPromptOutcome = withContext(Dispatchers.Main.immediate) {
        // BiometricPrompt 的创建与唤起必须在主线程执行
        suspendCancellableCoroutine { continuation ->
            val executor = ContextCompat.getMainExecutor(activity)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (!continuation.isActive) return
                    val unlockedCipher = result.cryptoObject?.cipher
                    if (unlockedCipher != null) {
                        continuation.resume(BiometricPromptOutcome.Success(unlockedCipher))
                    } else {
                        continuation.resume(
                            BiometricPromptOutcome.Failure(
                                reason = BiometricFailureReason.CRYPTO_ERROR,
                                message = "生物识别加密对象缺失，请稍后重试",
                            ),
                        )
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (!continuation.isActive) return
                    val reason = mapPromptErrorCode(errorCode)
                    val message = errString.toString().ifBlank { fallbackErrorMessage(reason) }
                    continuation.resume(BiometricPromptOutcome.Failure(reason, message))
                }

                override fun onAuthenticationFailed() {
                    // 单次识别未匹配时系统弹窗会保持打开并提示重试，此处不结束协程
                }
            }

            val prompt = BiometricPrompt(activity, executor, callback)
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(config.title)
                .apply {
                    config.subtitle?.takeIf { it.isNotBlank() }?.let(::setSubtitle)
                    config.description?.takeIf { it.isNotBlank() }?.let(::setDescription)
                }
                .setNegativeButtonText(config.negativeButtonText)
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .setConfirmationRequired(config.confirmationRequired)
                .build()

            // 调用方协程取消（如页面销毁）时同步关闭系统认证弹窗
            continuation.invokeOnCancellation {
                prompt.cancelAuthentication()
            }

            try {
                prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
            } catch (throwable: Throwable) {
                if (continuation.isActive) {
                    continuation.resume(
                        BiometricPromptOutcome.Failure(
                            reason = BiometricFailureReason.CRYPTO_ERROR,
                            message = throwable.localizedMessage.orEmpty().ifBlank { "启动生物识别失败" },
                        ),
                    )
                }
            }
        }
    }

    private fun mapPromptErrorCode(errorCode: Int): BiometricFailureReason = when (errorCode) {
        // 点击负向按钮（如“使用密码登录”）归类为用户主动取消，由上层平滑降级
        BiometricPrompt.ERROR_USER_CANCELED,
        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
        BiometricPrompt.ERROR_CANCELED,
        -> BiometricFailureReason.USER_CANCELED

        BiometricPrompt.ERROR_LOCKOUT,
        BiometricPrompt.ERROR_LOCKOUT_PERMANENT,
        -> BiometricFailureReason.LOCKOUT

        BiometricPrompt.ERROR_NO_BIOMETRICS,
        BiometricPrompt.ERROR_HW_NOT_PRESENT,
        BiometricPrompt.ERROR_HW_UNAVAILABLE,
        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL,
        -> BiometricFailureReason.NOT_AVAILABLE

        else -> BiometricFailureReason.CRYPTO_ERROR
    }

    private fun fallbackErrorMessage(reason: BiometricFailureReason): String = when (reason) {
        BiometricFailureReason.USER_CANCELED -> "已取消生物识别验证"
        BiometricFailureReason.LOCKOUT -> "验证失败次数过多，请稍后再试或使用密码登录"
        BiometricFailureReason.NOT_AVAILABLE -> "当前设备暂不支持或未录入生物识别信息"
        BiometricFailureReason.NOT_ENROLLED_LOCALLY -> "尚未开启生物识别登录"
        BiometricFailureReason.KEY_INVALIDATED -> "系统生物信息已变更，请重新使用密码登录后开启"
        BiometricFailureReason.CRYPTO_ERROR -> "生物识别验证失败，请重试"
    }
}
