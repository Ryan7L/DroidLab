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
import androidx.core.view.isVisible
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.dpToPx
import com.ryan.wanandroid.common.ext.hideKeyboard
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.InputTextManager
import com.ryan.wanandroid.common.utils.KeyboardOverlapHelper
import com.ryan.wanandroid.common.utils.ParallaxHelper
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.databinding.ActivityAuthBinding
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.model.LoginInfoEntity
import com.ryan.wanandroid.feature.login.vm.AuthResult
import com.ryan.wanandroid.feature.login.vm.AuthViewModel
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection

class AuthActivity : BaseMvvmActivity(), SwipeBackAbility.Direction {
    
    override val vb: ActivityAuthBinding by viewBinding(ActivityAuthBinding::inflate)
    override val vm: AuthViewModel by viewModels()
    
    companion object {
        private const val FADE_DURATION = 200L
        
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
        
        @JvmStatic
        fun startQuickLogin(context: Context) {
            QuickLoginActivity.startForUse(context, true)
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
    
    /** 「使用快捷登录」结果回调：成功则提示并结束页面，失败则提示失败 */
    private val useQuickLoginLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                ToastMaker.showShort(getString(R.string.quick_sign_in_successful))
                finish()
            } else {
                ToastMaker.showShort(getString(R.string.quick_sign_in_failed))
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
    
    
    override fun addObserver(scope: kotlinx.coroutines.CoroutineScope) {
        super.addObserver(scope)
        vm.loginState.collectIn(scope) { result ->
            handleAuthResult(result, ::loginSuccess)
        }
        vm.registerState.collectIn(scope) { result ->
            handleAuthResult(result, ::registerSuccess)
        }
    }
    
    /** 统一处理登录/注册结果：成功执行对应回调，失败统一展示错误态 + Toast */
    private fun <T> handleAuthResult(result: Result<T>?, onSuccess: (T) -> Unit) {
        result?.onSuccess { data -> onSuccess(data) }?.onFailure { e ->
                vb.submit.showError(1500L)
                ToastMaker.showShort(e.message ?: getString(R.string.unknown_error))
            }
    }
    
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
            vm.login(username, password, false)
        } else {
            val repassword = vb.pwdAgainEt.text.toString()
            vm.register(username, password, repassword)
        }
    }
    
    private fun loginSuccess(data: AuthResult) {
        vb.submit.showSucceed()
        LoginEvent(true).post()
        if (data.isBiometric) {
            finish()
        } else {
            tryOpenLoginByBiometric(data.userName, data.pwd)
        }
    }
    
    private fun registerSuccess(data: AuthResult) {
        vb.submit.showSucceed()
        LoginEvent(true).post()
        tryOpenLoginByBiometric(data.userName, data.pwd)
    }
    
    fun loginByBiometric(username: String, password: String) {
        vm.login(username, password, true)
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
        val intent = QuickLoginActivity.buildOpenIntent(this, LoginInfoEntity(username, password))
        openQuickLoginLauncher.launch(intent)
    }
    
    fun tryUseLoginByBiometric() {
        val intent = QuickLoginActivity.buildUseIntentForResult(this, false)
        useQuickLoginLauncher.launch(intent)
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