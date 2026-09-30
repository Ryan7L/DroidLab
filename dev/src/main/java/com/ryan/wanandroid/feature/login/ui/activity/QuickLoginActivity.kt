package com.ryan.wanandroid.feature.login.ui.activity

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.text.TextUtils
import androidx.activity.viewModels
import com.ryan.dev.common.base.BaseActivity
import com.ryan.dev.domain.model.AuthModel
import com.ryan.dev.domain.model.LoginCredentials
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.ext.collectResult
import com.ryan.wanandroid.common.ext.decodeBase64ToBytes
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.biometric.BiometricHelper
import com.ryan.wanandroid.databinding.ActivityQuickLoginBinding
import com.ryan.wanandroid.feature.login.LoginCredentialsHolder
import com.ryan.wanandroid.feature.login.QuickLoginEntry
import com.ryan.wanandroid.feature.login.QuickLoginStore
import com.ryan.wanandroid.feature.login.vm.QuickAuthViewModel
import kotlinx.coroutines.CoroutineScope
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection

/**
 * 快捷登录（生物认证）页。
 *
 * 入口模式见 [QuickLoginEntry]；凭据经 [LoginCredentialsHolder] 进程内传递，不走 Intent。
 */
class QuickLoginActivity : BaseActivity(), SwipeBackAbility.Direction {

    override val vb: ActivityQuickLoginBinding by viewBinding(ActivityQuickLoginBinding::inflate)
    override val vm: QuickAuthViewModel by viewModels()

    companion object {
        private const val PARAMS_FALLBACK_TO_PASSWORD = "fallbackToPasswordLogin"

        const val RESULT_CODE_FAILED = RESULT_FIRST_USER + 1

        /** 开启快捷登录：需先 [LoginCredentialsHolder.set]。 */
        fun buildEnableIntent(context: Context): Intent =
            Intent(context, QuickLoginActivity::class.java)

        /** 使用快捷登录，结果回调给调用方。 */
        fun buildUseIntentForResult(context: Context, fallbackToPasswordLogin: Boolean): Intent =
            Intent(context, QuickLoginActivity::class.java).apply {
                putExtra(PARAMS_FALLBACK_TO_PASSWORD, fallbackToPasswordLogin)
            }

        /** 不需要接收结果的场景（如启动页直接尝试快捷登录）。 */
        fun startForUse(context: Context, fallbackToPasswordLogin: Boolean) {
            val activity: Activity? = context as? Activity
                ?: if (context is ContextWrapper && context.baseContext is Activity) {
                    context.baseContext as Activity
                } else {
                    null
                }
            context.startActivity(Intent(context, QuickLoginActivity::class.java).apply {
                putExtra(PARAMS_FALLBACK_TO_PASSWORD, fallbackToPasswordLogin)
                if (activity == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            })
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity?.overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            } else {
                @Suppress("DEPRECATION") activity?.overridePendingTransition(0, 0)
            }
        }
    }

    private lateinit var entry: QuickLoginEntry
    private lateinit var biometricHelper: BiometricHelper

    override fun initViews() {
        val fallback = intent.getBooleanExtra(PARAMS_FALLBACK_TO_PASSWORD, true)
        entry = LoginCredentialsHolder.consume()
            ?.let { QuickLoginEntry.Enable(it) }
            ?: QuickLoginEntry.Use(fallbackToPasswordLogin = fallback)

        biometricHelper = BiometricHelper(this)
        biometricHelper.onKeyPermanentlyInvalidated = {
            vm.clearSavedLoginInfo()
            finishWithFailed()
        }
    }

    override fun loadData() {
        if (!biometricHelper.canAuth()) {
            finishWithFailed()
            return
        }
        when (val e = entry) {
            is QuickLoginEntry.Enable -> tryEnableQuickLogin(e.credentials)
            is QuickLoginEntry.Use -> tryLoginByBiometric()
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        vm.loginEvent.collectResult(scope, onError = { finishWithFailed() }) {
            finishWithSuccess()
        }
    }

    private fun tryEnableQuickLogin(credentials: LoginCredentials) {
        biometricHelper.onAuthSuccess = { cipher ->
            if (vm.encodeAndSaveLoginInfo(cipher, credentials)) {
                finishWithSuccess()
            } else {
                finishWithFailed()
            }
        }
        biometricHelper.onAuthFailure = {}
        biometricHelper.onAuthError = { _, _ ->
            finishWithFailed()
        }
        biometricHelper.authForEncode(
            getString(R.string.whether_to_enable_quick_login), getString(R.string.not_enabled_yet)
        )
    }

    private fun tryLoginByBiometric() {
        val loginInfoStr: String = QuickLoginStore.cipherText
        val ivStr: String = QuickLoginStore.cipherIV
        if (TextUtils.isEmpty(loginInfoStr) || TextUtils.isEmpty(ivStr)) {
            finishWithFailed()
            return
        }
        biometricHelper.onAuthSuccess = { cipher ->
            val credentials = vm.decodeLoginInfo(cipher, loginInfoStr)
            if (credentials == null || credentials.isEmpty) {
                finishWithFailed()
            } else {
                vm.login(credentials.username, credentials.password)
            }
        }
        biometricHelper.onAuthFailure = {}
        biometricHelper.onAuthError = { _, _ ->
            finishWithFailed()
        }
        val ivBytes = ivStr.decodeBase64ToBytes()
        biometricHelper.authForDecode(
            ivBytes, getString(R.string.quick_sign_in), getString(R.string.password_sign_in)
        )
    }

    private fun finishWithFailed() {
        val fallback = entry is QuickLoginEntry.Use && (entry as QuickLoginEntry.Use).fallbackToPasswordLogin
        if (fallback) {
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
    override fun swipeBackDirection(): Int {
        return 0
    }
}
