package com.ryan.wanandroid.feature.login.ui.activity

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.TextUtils
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.ryan.dev.common.base.BaseActivity
import com.ryan.dev.common.network.AppError
import com.ryan.dev.domain.model.AuthModel
import com.ryan.dev.domain.model.LoginCredentials
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.ext.collectResult
import com.ryan.wanandroid.common.ext.dpToPx
import com.ryan.wanandroid.common.ext.hideKeyboard
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.common.utils.InputTextManager
import com.ryan.wanandroid.common.utils.KeyboardOverlapHelper
import com.ryan.wanandroid.common.utils.ParallaxHelper
import com.ryan.wanandroid.databinding.ActivityAuthBinding
import com.ryan.wanandroid.feature.login.LoginCredentialsHolder
import com.ryan.wanandroid.feature.login.vm.AuthViewModel
import kotlinx.coroutines.CoroutineScope
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection

class AuthActivity : BaseActivity(), SwipeBackAbility.Direction {
    
    override val vb: ActivityAuthBinding by viewBinding(ActivityAuthBinding::inflate)
    override val vm: AuthViewModel by viewModels()
    
    companion object {
        private const val FADE_DURATION = 200L
        
        /**
         * 统一登录入口：优先快捷登录（生物认证），失败回落密码登录页。
         * [LoginGate.loginStarter] 默认指向此方法。
         */
        @JvmStatic
        fun startLogin(context: Context) {
            QuickLoginActivity.startForUse(context, fallbackToPasswordLogin = true)
        }
        
        /** 仅打开密码登录/注册页。 */
        @JvmStatic
        fun startPasswordLogin(context: Context) {
            context.startActivity(Intent(context, AuthActivity::class.java))
            if (context is Activity) {
                context.applySwipeBackTransition(
                    isOpen = true,
                    enterAnim = R.anim.swipeback_activity_open_bottom_in,
                    exitAnim = R.anim.swipeback_activity_open_alpha_out
                )
            }
        }
        
        /** 统一处理 Activity 转场动画的版本兼容写法 */
        private fun Activity.applySwipeBackTransition(
            isOpen: Boolean, enterAnim: Int, exitAnim: Int
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(
                    if (isOpen) OVERRIDE_TRANSITION_OPEN else OVERRIDE_TRANSITION_CLOSE,
                    enterAnim,
                    exitAnim
                )
            } else {
                @Suppress("DEPRECATION") overridePendingTransition(enterAnim, exitAnim)
            }
        }
    }
    
    /** 当前表单模式 */
    private enum class Mode {
        LOGIN, REGISTER;
        
        val isLogin: Boolean get() = this == LOGIN
    }
    
    private var mode: Mode = Mode.LOGIN
    private var inputTextManager: InputTextManager? = null
    
    private var keyboardBinding: KeyboardOverlapHelper.Binding? = null
    private var parallaxHelper: ParallaxHelper? = null
    
    /** 「开启快捷登录」结果回调：成功则提示，并结束当前登录页 */
    private val openQuickLoginLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                ToastMaker.showShort(getString(R.string.enabled_quick_sign_in_successfully))
            }
            finish()
        }
    
    override fun applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(vb.titleBar) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            v.setPadding(0, bars.top, 0, 0)
            insets
        }
    }
    
    @SwipeBackDirection
    override fun swipeBackDirection() = SwipeBackDirection.BOTTOM
    
    override fun initViews() {
        keyboardBinding = KeyboardOverlapHelper.attach(
            rootView = vb.root,
            container = vb.container,
            targets = arrayOf(vb.submit),
            lifecycleOwner = this
        )
        
        setupParallax()
        
        inputTextManager =
            InputTextManager.with(this).addView(vb.accountEt).addView(vb.pwdEt).setMain(vb.submit)
                .build()
        
        vb.switchBtn.setOnClickListener { v ->
            v.hideKeyboard()
            applyMode(if (mode == Mode.LOGIN) Mode.REGISTER else Mode.LOGIN, animate = true)
        }
        vb.submit.setOnClickListener {
            vb.submit.hideKeyboard()
            onSubmitClick()
        }
        vb.pwdAgainEt.onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus ->
            doEyeAnim(hasFocus)
        }
        vb.pwdEt.onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus ->
            doEyeAnim(hasFocus)
        }
        
        applyMode(Mode.LOGIN, animate = false)
    }
    
    
    override fun addObserver(scope: CoroutineScope) {
        vm.loginEvent.collectResult(scope, onError = ::onAuthFailed) {
            onAuthSuccess(it)
        }
        vm.registerEvent.collectResult(scope, onError = ::onAuthFailed) {
            onAuthSuccess(it)
        }
    }
    
    /** 登录/注册成功：按钮打勾；未开启快捷登录时引导开启。 */
    private fun onAuthSuccess(user: AuthModel) {
        vb.submit.showSucceed()
        if (vm.isQuickLoginEnabled) {
            finish()
        } else {
            tryOpenLoginByBiometric(currentUsername(), currentPassword())
        }
    }
    
    /** 登录/注册失败：按钮错误态 + Toast。 */
    private fun onAuthFailed(error: AppError) {
        vb.submit.showError(1500L)
        ToastMaker.showShort(error.displayMessage)
    }
    
    private fun currentUsername() = vb.accountEt.text.toString().trim()
    
    private fun currentPassword() = vb.pwdEt.text.toString()
    
    private fun setupParallax() {
        val parallaxTargets = listOf(
            vb.bg1 to ParallaxHelper.Params((-40).dpToPx.toFloat(), (-20).dpToPx.toFloat()),
            vb.bg2 to ParallaxHelper.Params(40.dpToPx.toFloat(), (-20).dpToPx.toFloat()),
            vb.logo to ParallaxHelper.Params(30.dpToPx.toFloat(), 15.dpToPx.toFloat()),
            vb.welcomeTv to ParallaxHelper.Params(20.dpToPx.toFloat(), 10.dpToPx.toFloat()),
            vb.developBy to ParallaxHelper.Params(10.dpToPx.toFloat(), 5.dpToPx.toFloat()),
        )
        parallaxHelper = ParallaxHelper().apply {
            attach(this@AuthActivity, this@AuthActivity)
            parallaxTargets.forEach { (view, params) -> addTarget(view, params) }
        }
    }
    
    /** 切换登录/注册态：文案、显示态、确认密码框显示与否、InputTextManager 绑定 */
    private fun applyMode(target: Mode, animate: Boolean) {
        mode = target
        
        if (animate) {
            TransitionManager.beginDelayedTransition(
                vb.container, AutoTransition().apply { duration = FADE_DURATION })
        }
        changeSwitchState(target.isLogin)
        vb.submit.requestLayout()
    }
    
    private fun changeSwitchState(isLogin: Boolean) {
        vb.switchTv.text =
            if (isLogin) getString(R.string.go_to_sign_up) else getString(R.string.go_to_sign_in)
        vb.submit.text = if (isLogin) getString(R.string.sign_in) else getString(R.string.sign_up)
        vb.leftBtn.isVisible = !isLogin
        vb.rightBtn.isVisible = isLogin
        vb.pwdAgainEt.isVisible = !isLogin
        
        (vb.submit.layoutParams as ConstraintLayout.LayoutParams).topToBottom =
            if (isLogin) R.id.pwdEt else R.id.pwdAgainEt
        
        if (isLogin) {
            inputTextManager?.removeViews(vb.pwdAgainEt)
        } else {
            inputTextManager?.addViews(vb.pwdAgainEt)
            
        }
    }
    
    private fun onSubmitClick() {
        val username = vb.accountEt.text.toString().trim()
        val password = vb.pwdEt.text.toString()
        
        if (username.isEmpty() || password.isEmpty()) {
            ToastMaker.showShort(getString(R.string.account_or_password_empty))
            return
        }
        
        if (mode == Mode.REGISTER) {
            val repassword = vb.pwdAgainEt.text.toString()
            if (!TextUtils.equals(password, repassword)) {
                ToastMaker.showShort(getString(R.string.make_sure_that_the_password_is_the_same_for_the_two_times))
                return
            }
        }
        
        vb.submit.showProgress()
        if (mode == Mode.LOGIN) {
            vm.login(username, password)
        } else {
            val repassword = vb.pwdAgainEt.text.toString()
            vm.register(username, password, repassword)
        }
    }
    
    override fun finish() {
        super.finish()
        applySwipeBackTransition(
            isOpen = false,
            enterAnim = R.anim.swipeback_activity_close_alpha_in,
            exitAnim = R.anim.swipeback_activity_close_bottom_out
        )
    }
    
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        vb.logo.randomBlink()
    }
    
    private fun tryOpenLoginByBiometric(username: String, password: String) {
        LoginCredentialsHolder.set(LoginCredentials(username, password))
        openQuickLoginLauncher.launch(QuickLoginActivity.buildEnableIntent(this))
    }
    
    private fun doEyeAnim(close: Boolean) {
        if (close) {
            vb.logo.close(null)
        } else {
            vb.logo.open {
                vb.logo.randomBlink()
            }
        }
    }
}