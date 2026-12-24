package per.goweii.wanandroid.feature.login.activity

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import per.goweii.wanandroid.core.auth.BiometricAuthException
import per.goweii.wanandroid.core.auth.BiometricFailureReason
import per.goweii.wanandroid.core.auth.BiometricPromptConfig
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.ActivityQuickLoginBinding

/**
 * 生物识别快捷登录透明过渡页：直接复用 [per.goweii.wanandroid.core.auth.AuthManager.loginWithBiometric]，
 * 认证失败或用户取消时按需平滑降级至密码登录页。
 */
class QuickLoginActivity :
    BaseBindingActivity<ActivityQuickLoginBinding>(ActivityQuickLoginBinding::inflate),
    SwipeBackAbility.Direction {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    private var startPasswordLoginOnFail: Boolean = false
    private var hasStartedAuth: Boolean = false

    override fun initView(savedInstanceState: Bundle?) {
        startPasswordLoginOnFail = intent.getBooleanExtra(PARAMS_START_PASSWORD_LOGIN_ON_FAIL, false)
    }

    override fun loadData() {
        if (hasStartedAuth) return
        hasStartedAuth = true

        val authManager = appContainer.authManager
        if (!authManager.canUseBiometricLogin()) {
            finishWithFailed()
            return
        }

        lifecycleScope.launch {
            val result = authManager.loginWithBiometric(
                activity = this@QuickLoginActivity,
                promptConfig = BiometricPromptConfig(
                    title = getString(R.string.quick_sign_in),
                    subtitle = authManager.biometricBoundUsername?.takeIf { it.isNotBlank() },
                    negativeButtonText = getString(R.string.password_sign_in),
                ),
            )
            when (result) {
                is AppResult.Success -> {
                    ToastMaker.showShort(getString(R.string.quick_sign_in_successful))
                    finishWithSuccess()
                }

                is AppResult.Error -> {
                    val reason = (result.throwable as? BiometricAuthException)?.reason
                    if (reason != BiometricFailureReason.USER_CANCELED && result.message.isNotBlank()) {
                        ToastMaker.showShort(result.message)
                    }
                    finishWithFailed()
                }
            }
        }
    }

    private fun finishWithFailed() {
        if (startPasswordLoginOnFail) {
            AuthActivity.startPasswordLogin(this)
        }
        setResult(RESULT_CODE_FAILED)
        finish()
    }

    private fun finishWithSuccess() {
        setResult(RESULT_OK)
        finish()
    }

    @SwipeBackDirection
    override fun swipeBackDirection(): Int = 0

    companion object {
        private const val PARAMS_START_PASSWORD_LOGIN_ON_FAIL = "startPasswordLoginOnFail"
        const val RESULT_CODE_FAILED = RESULT_FIRST_USER + 1

        @JvmStatic
        fun startForUse(context: Context, startPasswordLoginOnFail: Boolean) {
            val activity = findActivity(context)
            context.startActivity(
                Intent(context, QuickLoginActivity::class.java).apply {
                    putExtra(PARAMS_START_PASSWORD_LOGIN_ON_FAIL, startPasswordLoginOnFail)
                    if (activity == null) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                },
            )
            @Suppress("DEPRECATION")
            activity?.overridePendingTransition(0, 0)
        }

        private fun findActivity(context: Context): Activity? {
            var current: Context? = context
            while (current is ContextWrapper) {
                if (current is Activity) return current
                current = current.baseContext
            }
            return null
        }
    }
}
