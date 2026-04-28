package com.ryan.wanandroid.ui.module.login.ui.activity

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.text.TextUtils
import androidx.activity.viewModels
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.base.mvvm.vm.onError
import com.ryan.droidlab.core.base.mvvm.vm.onLoading
import com.ryan.droidlab.core.base.mvvm.vm.onSuccess
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.utils.Base64Utils.decodeToBytes
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityQuickLoginBinding
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.model.model.UserEntity
import com.ryan.wanandroid.model.model.LoginInfoEntity
import com.ryan.wanandroid.ui.module.login.vm.QuickAuthViewModel
import com.ryan.wanandroid.utils.biometric.BiometricHelper
import kotlinx.coroutines.CoroutineScope
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection

class QuickLoginActivity : BaseMvvmActivity(), SwipeBackAbility.Direction {
    override val vb: ActivityQuickLoginBinding by viewBinding(ActivityQuickLoginBinding::inflate)
    override val vm: QuickAuthViewModel by viewModels()

    companion object {
        private const val PARAMS_OPEN_OR_USE = "openOrUse"
        private const val PARAMS_START_PASSWORD_LOGIN_ON_FAIL = "startPasswordLoginOnFail"

        const val PARAMS_LOGIN_INFO = "login_info"
        const val RESULT_CODE_FAILED = RESULT_FIRST_USER + 1

        fun startForOpen(activity: Activity, loginInfoEntity: LoginInfoEntity, reqCode: Int) {
            activity.startActivityForResult(Intent(activity, QuickLoginActivity::class.java).apply {
                putExtra(PARAMS_OPEN_OR_USE, true)
                putExtra(PARAMS_LOGIN_INFO, loginInfoEntity)
            }, reqCode)
            activity.overridePendingTransition(0, 0)
        }

        fun startForUse(activity: Activity, startPasswordLoginOnFail: Boolean, reqCode: Int) {
            activity.startActivityForResult(Intent(activity, QuickLoginActivity::class.java).apply {
                putExtra(PARAMS_OPEN_OR_USE, false)
                putExtra(PARAMS_START_PASSWORD_LOGIN_ON_FAIL, startPasswordLoginOnFail)
            }, reqCode)
            activity.overridePendingTransition(0, 0)
        }

        fun startForUse(context: Context, startPasswordLoginOnFail: Boolean) {
            val activity: Activity? = if (context is Activity) {
                context
            } else {
                if (context is ContextWrapper && context.baseContext is Activity) {
                    context.baseContext as Activity
                } else {
                    null
                }
            }
            context.startActivity(Intent(context, QuickLoginActivity::class.java).apply {
                putExtra(PARAMS_OPEN_OR_USE, false)
                putExtra(PARAMS_START_PASSWORD_LOGIN_ON_FAIL, startPasswordLoginOnFail)
                if (activity == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            })
            activity?.overridePendingTransition(0, 0)
        }
    }

    private var openOrUse = false
    private var startPasswordLoginOnFail = false
    private lateinit var biometricHelper: BiometricHelper


    override fun initViews() {
        openOrUse = intent.getBooleanExtra(PARAMS_OPEN_OR_USE, openOrUse)
        startPasswordLoginOnFail =
            intent.getBooleanExtra(PARAMS_START_PASSWORD_LOGIN_ON_FAIL, startPasswordLoginOnFail)
        biometricHelper = BiometricHelper(this)
    }

    override fun loadData() {
        if (!biometricHelper.canAuth()) {
            finishWithFailed()
            return
        }
        if (openOrUse) {
            val loginInfoEntity =
                intent.getSerializableExtra(PARAMS_LOGIN_INFO) as? LoginInfoEntity?
            tryOpenLoginByBiometric(loginInfoEntity)
        } else {
            tryLoginByBiometric()
        }
    }

    private fun tryOpenLoginByBiometric(loginInfoEntity: LoginInfoEntity?) {
        biometricHelper.onAuthSuccess = { cipher ->
            if (vm.encodeAndSaveLoginInfo(cipher, loginInfoEntity)) {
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
            getString(R.string.whether_to_enable_quick_login),
            getString(R.string.not_enabled_yet)
        )
    }

    private fun tryLoginByBiometric() {
        val loginInfoStr: String = vm.loginInfo
        val ivStr: String = vm.cipherIV
        if (TextUtils.isEmpty(loginInfoStr) || TextUtils.isEmpty(ivStr)) {
            finishWithFailed()
            return
        }
        biometricHelper.onAuthSuccess = { cipher ->
            val loginInfoEntity = vm.decodeLoginInfo(cipher, loginInfoStr)
            if (loginInfoEntity == null || loginInfoEntity.isEmpty) {
                finishWithFailed()
            } else {
                vm.login(loginInfoEntity.username, loginInfoEntity.password)
            }
        }
        biometricHelper.onAuthFailure = {}
        biometricHelper.onAuthError = { _, _ ->
            finishWithFailed()
        }
        val ivBytes = decodeToBytes(ivStr)
        biometricHelper.authForDecode(
            ivBytes,
            getString(R.string.quick_sign_in),
            getString(R.string.password_sign_in)
        )
    }

    private fun finishWithFailed() {
        if (!openOrUse) {
            if (startPasswordLoginOnFail) {
                AuthActivity.startPasswordLogin(this)
            }
        }
        setResult(RESULT_CODE_FAILED)
        finish()
    }

    private fun finishWithSuccess() {
        setResult(RESULT_OK)
        finish()
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
//        vm.loginEvent.collectIn(scope){
//            it.onSuccess {data->
//                dismissLoadingDialog()
//                loginSuccess(data)
//            }.onLoading {
//                showLoadingDialog()
//            }.onError {
//                dismissLoadingDialog()
//                loginFailed()
//            }
//        }
        vm.loginEvent.collectIn(scope){
            it.onSuccess {data->
                dismissLoadingDialog()
                loginSuccess(data)
            }.onFailure {
                loginFailed()
            }
        }
    }

    private fun loginSuccess(data: UserEntity) {
        LoginEvent(true).post()
        finishWithSuccess()
    }

    private fun loginFailed() {
        finishWithFailed()
    }

    @SwipeBackDirection
    override fun swipeBackDirection(): Int {
        return 0
    }
}