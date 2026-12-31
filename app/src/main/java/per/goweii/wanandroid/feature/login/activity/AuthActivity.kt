package per.goweii.wanandroid.feature.login.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.core.auth.BiometricAuthException
import per.goweii.wanandroid.core.auth.BiometricFailureReason
import per.goweii.wanandroid.core.auth.BiometricPromptConfig
import per.goweii.wanandroid.core.auth.BiometricStatus
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.findActivity
import per.goweii.wanandroid.core.ext.hideSoftInput
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.databinding.ActivityAuthBinding
import per.goweii.wanandroid.feature.login.ui.AuthMotionController
import per.goweii.wanandroid.feature.login.viewmodel.AuthMode
import per.goweii.wanandroid.feature.login.viewmodel.AuthUiEvent
import per.goweii.wanandroid.feature.login.viewmodel.AuthUiState
import per.goweii.wanandroid.feature.login.viewmodel.AuthViewModel
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.ui.widget.MotionActionButton.State
import kotlin.time.Duration.Companion.milliseconds

/**
 * 账号登录 / 注册单页容器（M3 视觉重构版）：
 * 聚焦于界面绑定、状态订阅与生物识别鉴权；状态管理由 [AuthViewModel] 统一承载，
 * 软键盘跟手动画、悬浮 Logo 停靠与表单过渡由 [AuthMotionController] 驱动。
 */
class AuthActivity :
    BaseBindingActivity<ActivityAuthBinding>(ActivityAuthBinding::inflate) {
    
    override val applyDefaultBottomSystemBarInset: Boolean = false
    
    private val viewModel by viewModels<AuthViewModel> {
        viewModelFactory { AuthViewModel(appContainer.authManager) }
    }
    
    private lateinit var motionController: AuthMotionController
    private var authenticated = false
    private var handlingBiometricPrompt: Boolean = false
    private var renderedMode: AuthMode? = null
    
    override fun initView(savedInstanceState: Bundle?) {
        motionController = AuthMotionController(binding).apply {
            attach()
        }
        
        val closeAction = View.OnClickListener {
            binding.root.hideSoftInput()
            finish()
        }
        binding.btnClose.setOnClickListener(closeAction)
        binding.btnSkipGuest.setOnClickListener(closeAction)
        
        binding.tvModeLogin.setOnClickListener { viewModel.switchMode(AuthMode.LOGIN) }
        binding.tvModeRegister.setOnClickListener { viewModel.switchMode(AuthMode.REGISTER) }
        
        setupFormInteractions()
        
        val biometricAction = View.OnClickListener {
            binding.root.hideSoftInput()
            performBiometricQuickLogin()
        }
        binding.btnBiometricLogin.setOnClickListener(biometricAction)
        binding.cardQuickLogin.setOnClickListener(biometricAction)
        
        renderState(viewModel.uiState.value, animateMode = false)
        if (savedInstanceState == null) {
            motionController.playEntranceIfNeeded()
        }
    }
    
    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            renderState(state, animateMode = renderedMode != null)
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is AuthUiEvent.PasswordAuthSuccess -> {
                    showSuccess()
                    handlePasswordAuthSuccess(event.username, event.password)
                }
                
                is AuthUiEvent.Error -> {
                    motionController.showError()
                    ToastMaker.showShort(event.message)
                }
            }
        }
    }
    
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        motionController.syncMascot(hasFocus)
    }
    
    override fun onDestroy() {
        motionController.dispose()
        super.onDestroy()
    }
    
    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(
            R.anim.activity_close_alpha_in,
            R.anim.auth_exit,
        )
    }
    
    private fun setupFormInteractions() {
        binding.etAccount.doAfterTextChanged { updateSubmitReadyState(animate = true) }
        binding.etPassword.doAfterTextChanged { updateSubmitReadyState(animate = true) }
        binding.etConfirmPassword.doAfterTextChanged { updateSubmitReadyState(animate = true) }
        
        binding.etAccount.setOnEditorActionListener { _, actionId, _ ->
            actionId == EditorInfo.IME_ACTION_NEXT && binding.etPassword.requestFocus()
        }
        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            val isRegister = viewModel.uiState.value.isRegisterMode
            when {
                !isRegister && actionId == EditorInfo.IME_ACTION_DONE -> {
                    submitAuth()
                    true
                }
                
                // 部分输入法在切换模式后的第一帧仍会发送之前的“完成”。
                isRegister && (actionId == EditorInfo.IME_ACTION_NEXT || actionId == EditorInfo.IME_ACTION_DONE) -> {
                    binding.etConfirmPassword.requestFocus()
                    true
                }
                
                else -> false
            }
        }
        binding.etConfirmPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitAuth()
                true
            } else {
                false
            }
        }
        
        binding.btnSubmit.setOnClickListener { submitAuth() }
    }
    
    private fun renderState(state: AuthUiState, animateMode: Boolean) {
        if (renderedMode != state.mode) {
            val isRegister = state.isRegisterMode
            val password = binding.etPassword
            val action = if (isRegister) EditorInfo.IME_ACTION_NEXT else EditorInfo.IME_ACTION_DONE
            val refreshInput = password.hasFocus() && password.imeOptions != action
            password.imeOptions = action
            if (!isRegister && binding.etConfirmPassword.hasFocus()) {
                password.requestFocus()
            }
            motionController.applyMode(isRegister = isRegister, animate = animateMode)
            if (refreshInput) {
                getSystemService(InputMethodManager::class.java)?.restartInput(password)
            }
            renderedMode = state.mode
            updateSubmitReadyState(animate = animateMode)
        }
        
        if (!authenticated) {
            renderSubmitting(if (state.isSubmitting) State.LOADING else State.IDLE)
        }
        binding.cardQuickLogin.isVisible = state.canUseBiometric
        if (state.canUseBiometric) {
            binding.tvQuickLoginSubtitle.text = state.biometricBoundUsername?.let { username ->
                getString(R.string.auth_quick_login_subtitle_user, username)
            } ?: getString(R.string.auth_quick_login_subtitle)
        }
    }
    
    private fun updateSubmitReadyState(animate: Boolean) {
        val isRegister = viewModel.uiState.value.isRegisterMode
        val ready = !binding.etAccount.text.isNullOrBlank() &&
                !binding.etPassword.text.isNullOrEmpty() &&
                (!isRegister || !binding.etConfirmPassword.text.isNullOrEmpty())
        motionController.updateSubmitAlpha(ready = ready, animate = animate)
    }
    
    private fun submitAuth() {
        if (authenticated || handlingBiometricPrompt || viewModel.uiState.value.isSubmitting) return
        val username = binding.etAccount.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()
        if (username.isEmpty()) {
            ToastMaker.showShort(getString(R.string.please_enter_your_username))
            binding.etAccount.requestFocus()
            motionController.showError(binding.tilAccount)
            return
        }
        if (password.isEmpty()) {
            ToastMaker.showShort(getString(R.string.please_enter_your_password))
            binding.etPassword.requestFocus()
            motionController.showError(binding.tilPassword)
            return
        }
        if (viewModel.uiState.value.isRegisterMode) {
            val repassword = binding.etConfirmPassword.text?.toString().orEmpty()
            if (password != repassword) {
                ToastMaker.showShort(
                    getString(R.string.make_sure_that_the_password_is_the_same_for_the_two_times),
                )
                binding.etConfirmPassword.requestFocus()
                motionController.showError(binding.tilConfirmPassword)
                return
            }
            binding.btnSubmit.hideSoftInput()
            viewModel.register(username, password, repassword)
        } else {
            binding.btnSubmit.hideSoftInput()
            viewModel.login(username, password)
        }
    }
    
    private fun performBiometricQuickLogin() {
        if (handlingBiometricPrompt || authenticated || viewModel.uiState.value.isSubmitting) return
        val authManager = appContainer.authManager
        if (!authManager.canUseBiometricLogin()) {
            viewModel.refreshBiometricState()
            return
        }
        handlingBiometricPrompt = true
        lifecycleScope.launch {
            try {
                val result = authManager.loginWithBiometric(
                    activity = this@AuthActivity,
                    promptConfig = BiometricPromptConfig(
                        title = getString(R.string.quick_sign_in),
                        subtitle = authManager.biometricBoundUsername?.takeIf { it.isNotBlank() },
                        negativeButtonText = getString(R.string.password_sign_in),
                    ),
                )
                when (result) {
                    is AppResult.Success -> {
                        ToastMaker.showShort(getString(R.string.quick_sign_in_successful))
                        showSuccess()
                        finishWithFeedback()
                    }
                    
                    is AppResult.Error -> {
                        val reason = (result.throwable as? BiometricAuthException)?.reason
                        if (reason != BiometricFailureReason.USER_CANCELED && result.message.isNotBlank()) {
                            ToastMaker.showShort(result.message)
                        }
                    }
                }
            } finally {
                handlingBiometricPrompt = false
            }
        }
    }
    
    private fun renderSubmitting(state: State) {
        val unlocked = state == State.IDLE
        binding.tvModeLogin.isEnabled = unlocked
        binding.tvModeRegister.isEnabled = unlocked
        binding.cardQuickLogin.isEnabled = unlocked
        binding.btnBiometricLogin.isEnabled = unlocked
        binding.tilAccount.isEnabled = unlocked
        binding.tilPassword.isEnabled = unlocked
        binding.tilConfirmPassword.isEnabled = unlocked && viewModel.uiState.value.isRegisterMode
        val description = when (state) {
            State.IDLE -> null
            State.LOADING -> getString(R.string.loading)
            State.SUCCESS -> getString(R.string.auth_success)
        }
        binding.btnSubmit.show(state, description)
    }
    
    private fun showSuccess() {
        authenticated = true
        renderSubmitting(State.SUCCESS)
    }
    
    private fun finishWithFeedback() {
        lifecycleScope.launch {
            // 鉴权已完成。仅为成功反馈保留短暂展示时间，不依赖动画结束回调执行业务。
            if (motionController.motion.enabled) delay(motionController.motion.medium.milliseconds)
            if (!isFinishing && !isDestroyed) finish()
        }
    }
    
    private fun handlePasswordAuthSuccess(username: String, password: String) {
        if (handlingBiometricPrompt) return
        val authManager = appContainer.authManager
        if (authManager.getBiometricStatus() != BiometricStatus.AVAILABLE) {
            finishWithFeedback()
            return
        }
        handlingBiometricPrompt = true
        lifecycleScope.launch {
            try {
                val result = authManager.enableBiometricLogin(
                    activity = this@AuthActivity,
                    username = username,
                    password = password,
                    promptConfig = BiometricPromptConfig(
                        title = getString(R.string.whether_to_enable_quick_login),
                        negativeButtonText = getString(R.string.not_enabled_yet),
                    ),
                )
                if (result is AppResult.Success) {
                    ToastMaker.showShort(getString(R.string.enabled_quick_sign_in_successfully))
                }
            } finally {
                handlingBiometricPrompt = false
                if (!isFinishing && !isDestroyed) {
                    finish()
                }
            }
        }
    }
    
    companion object {
        @JvmStatic
        fun startPasswordLogin(context: Context) {
            val activity = context.findActivity()
            val intent = Intent(context, AuthActivity::class.java).apply {
                if (activity == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            @Suppress("DEPRECATION")
            activity?.overridePendingTransition(
                R.anim.auth_enter,
                R.anim.activity_open_alpha_out,
            )
        }
        
        @JvmStatic
        fun startQuickLogin(context: Context) {
            val canBiometric = runCatching {
                AuthManager.getInstance().canUseBiometricLogin()
            }.getOrDefault(false)
            if (canBiometric) {
                QuickLoginActivity.startForUse(context, startPasswordLoginOnFail = true)
            } else {
                startPasswordLogin(context)
            }
        }
    }
}
