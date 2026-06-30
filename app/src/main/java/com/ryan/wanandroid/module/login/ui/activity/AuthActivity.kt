package com.ryan.wanandroid.module.login.ui.activity

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.TextUtils
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.View
import androidx.activity.viewModels
import androidx.constraintlayout.widget.ConstraintLayout
import com.ryan.devdroid.common.ext.collectIn
import com.ryan.devdroid.common.ext.viewBinding
import com.ryan.devdroid.common.utils.InputTextManager
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.databinding.ActivityAuthBinding
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.module.login.model.LoginInfoEntity
import com.ryan.wanandroid.module.login.vm.AuthResult
import com.ryan.wanandroid.module.login.vm.AuthViewModel
import com.ryan.wanandroid.utils.InputMethodUtils
import com.ryan.wanandroid.utils.SoftInputHelper
import com.ryan.wanandroid.utils.display.DisplayInfoUtils
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection

class AuthActivity : BaseMvvmActivity(), SwipeBackAbility.Direction, View.OnClickListener {
    override val vb: ActivityAuthBinding by viewBinding(ActivityAuthBinding::inflate)
    override val vm: AuthViewModel by viewModels()
    
    companion object {
        private const val REQ_CODE_OPEN_QUICK_LOGIN = 1
        private const val REQ_CODE_USE_QUICK_LOGIN = 2
        
        private const val FADE_DURATION = 200L
        
        @JvmStatic
        fun startPasswordLogin(context: Context) {
            context.startActivity(Intent(context, AuthActivity::class.java))
            if (context is Activity) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    context.overrideActivityTransition(
                        OVERRIDE_TRANSITION_OPEN,
                        R.anim.swipeback_activity_open_bottom_in,
                        R.anim.swipeback_activity_open_alpha_out
                    )
                } else {
                    @Suppress("DEPRECATION") context.overridePendingTransition(
                        R.anim.swipeback_activity_open_bottom_in,
                        R.anim.swipeback_activity_open_alpha_out
                    )
                }
            }
        }
        
        @JvmStatic
        fun startQuickLogin(context: Context) {
            QuickLoginActivity.startForUse(context, true)
        }
    }
    
    /** 当前表单模式 */
    private enum class Mode { LOGIN, REGISTER }
    
    private lateinit var mSoftInputHelper: SoftInputHelper
    
    private var mode: Mode = Mode.LOGIN
    private var inputTextManager: InputTextManager? = null
    
    @SwipeBackDirection
    override fun swipeBackDirection() = SwipeBackDirection.BOTTOM
    
    override fun initViews() {
        val pt =
            DisplayInfoUtils.getInstance().statusBarHeight + resources.getDimensionPixelSize(R.dimen.action_bar_height)
        vb.rlInput.setPadding(0, pt, 0, 0)
        
        mSoftInputHelper = SoftInputHelper.attach(this).moveBy(vb.rlInput).moveWithScroll()
        mSoftInputHelper.moveWith(
            vb.svSubmit, vb.pivAccount, vb.pivPassword, vb.pivPasswordAgain
        )
        
        inputTextManager =
            InputTextManager.with(this).addView(vb.pivAccount).addView(vb.pivPassword)
                .setMain(vb.svSubmit).build()
        vb.llSwitch.setOnClickListener(this)
        vb.svSubmit.setOnClickListener(this)
        vb.pivPassword.onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus ->
            doEyeAnim(hasFocus)
        }
        vb.pivPasswordAgain.onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus ->
            doEyeAnim(hasFocus)
        }
        
        applyMode(Mode.LOGIN, animate = false)
    }
    
    override fun loadData() {}
    
    override fun addObserver(scope: kotlinx.coroutines.CoroutineScope) {
        super.addObserver(scope)
        vm.loginState.collectIn(scope) {
            it?.onSuccess { data ->
                loginSuccess(data)
            }?.onFailure { e ->
                vb.svSubmit.showError()
                ToastMaker.showShort(e.message ?: "未知错误")
            }
            
        }
        vm.registerState.collectIn(scope) {
            it?.onSuccess { data ->
                registerSuccess(data)
            }?.onFailure { e ->
                vb.svSubmit.showError()
                ToastMaker.showShort(e.message ?: "未知错误")
            }
        }
    }
    
    override fun onClick(v: View?) {
        when (v?.id) {
            R.id.ll_switch -> {
                applyMode(if (mode == Mode.LOGIN) Mode.REGISTER else Mode.LOGIN, animate = true)
            }
            
            R.id.sv_submit -> {
                InputMethodUtils.hide(vb.svSubmit)
                vb.svSubmit.showProgress()
                if (mode == Mode.LOGIN) doLogin() else doRegister()
            }
        }
    }
    
    /** 切换登录/注册态：文案、箭头朝向、确认密码框显示与否、SubmitView 绑定 */
    private fun applyMode(target: Mode, animate: Boolean) {
        mode = target
        
        if (animate) {
            TransitionManager.beginDelayedTransition(
                vb.rlForm, AutoTransition().apply { duration = FADE_DURATION })
        }
        
        when (target) {
            Mode.LOGIN -> {
                vb.tvSwitch.text = getString(R.string.go_to_sign_up)
                vb.ivSwitchArrowLeft.visibility = View.INVISIBLE
                vb.ivSwitchArrowRight.visibility = View.VISIBLE
                vb.svSubmit.text = getString(R.string.sign_in)
                inputTextManager?.removeViews(vb.pivPasswordAgain)
                (vb.svSubmit.layoutParams as ConstraintLayout.LayoutParams).topToBottom =
                    R.id.piv_password
                vb.pivPasswordAgain.visibility = View.GONE
            }
            
            Mode.REGISTER -> {
                vb.tvSwitch.text = getString(R.string.go_to_sign_in)
                vb.ivSwitchArrowLeft.visibility = View.VISIBLE
                vb.ivSwitchArrowRight.visibility = View.INVISIBLE
                vb.svSubmit.text = getString(R.string.sign_up)
                inputTextManager?.addViews(vb.pivPasswordAgain)
                vb.pivPasswordAgain.visibility = View.VISIBLE
                // 确认密码框可见后，提交按钮需要排到它下面，避免重叠
                (vb.svSubmit.layoutParams as ConstraintLayout.LayoutParams).topToBottom =
                    R.id.piv_password_again
            }
        }
        vb.svSubmit.requestLayout()
    }
    
    private fun doLogin() {
        val username = vb.pivAccount.text.toString()
        val password = vb.pivPassword.text.toString()
        vm.login(username, password, false)
    }
    
    private fun doRegister() {
        val password = vb.pivPassword.text.toString()
        val repassword = vb.pivPasswordAgain.text.toString()
        if (!TextUtils.equals(password, repassword)) {
            ToastMaker.showShort(getString(R.string.make_sure_that_the_password_is_the_same_for_the_two_times))
            return
        }
        val username = vb.pivAccount.text.toString()
        vm.register(username, password, repassword)
    }
    
    private fun loginSuccess(data: AuthResult) {
        vb.svSubmit.showSucceed()
        LoginEvent(true).post()
        if (data.isBiometric) {
            finish()
        } else {
            tryOpenLoginByBiometric(data.userName, data.pwd)
        }
    }
    
    private fun registerSuccess(data: AuthResult) {
        vb.svSubmit.showSucceed()
        LoginEvent(true).post()
        tryOpenLoginByBiometric(data.userName, data.pwd)
    }
    
    fun loginByBiometric(username: String, password: String) {
        vm.login(username, password, true)
    }
    
    override fun finish() {
        super.finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_CLOSE,
                R.anim.swipeback_activity_close_alpha_in,
                R.anim.swipeback_activity_close_bottom_out
            )
        } else {
            @Suppress("DEPRECATION") overridePendingTransition(
                R.anim.swipeback_activity_close_alpha_in, R.anim.swipeback_activity_close_bottom_out
            )
        }
    }
    
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_CODE_OPEN_QUICK_LOGIN -> {
                if (resultCode == RESULT_OK) {
                    ToastMaker.showShort(getString(R.string.enabled_quick_sign_in_successfully))
                }
                finish()
            }
            
            REQ_CODE_USE_QUICK_LOGIN -> {
                if (resultCode == RESULT_OK) {
                    ToastMaker.showShort(getString(R.string.quick_sign_in_successful))
                    finish()
                } else {
                    ToastMaker.showShort(getString(R.string.quick_sign_in_failed))
                }
            }
        }
    }
    
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        vb.lav.randomBlink()
    }
    
    private fun tryOpenLoginByBiometric(username: String, password: String) {
        QuickLoginActivity.startForOpen(
            this, LoginInfoEntity(username, password), REQ_CODE_OPEN_QUICK_LOGIN
        )
    }
    
    fun tryUseLoginByBiometric() {
        QuickLoginActivity.startForUse(this, false, REQ_CODE_USE_QUICK_LOGIN)
    }
    
    private fun doEyeAnim(close: Boolean) {
        if (close) {
            vb.lav.close(null)
        } else {
            vb.lav.open {
                vb.lav.randomBlink()
            }
        }
    }
}