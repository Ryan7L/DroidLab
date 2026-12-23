package per.goweii.wanandroid.feature.login.activity

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import per.goweii.refactory.auth.AuthManager
import per.goweii.refactory.auth.BiometricPromptConfig
import per.goweii.refactory.auth.BiometricStatus
import per.goweii.refactory.base.BaseBindingActivity
import per.goweii.refactory.di.appContainer
import per.goweii.refactory.ext.collectWhenStarted
import per.goweii.refactory.result.AppResult
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.adapter.FixedFragmentPagerAdapter
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.SoftInputHelper
import per.goweii.wanandroid.core.util.display.DisplayInfoUtils
import per.goweii.wanandroid.databinding.ActivityAuthBinding
import per.goweii.wanandroid.feature.login.fragment.LoginFragment
import per.goweii.wanandroid.feature.login.fragment.RegisterFragment
import per.goweii.wanandroid.feature.login.viewmodel.AuthHostCommand
import per.goweii.wanandroid.feature.login.viewmodel.AuthHostViewModel

/**
 * 账号登录 / 注册容器页（Kotlin + MVVM + AuthManager + 硬件生物识别凭证绑定，完整保留原版视差与眼睛动画样式）。
 */
class AuthActivity :
    BaseBindingActivity<ActivityAuthBinding>(ActivityAuthBinding::inflate),
    SwipeBackAbility.Direction {

    private val hostViewModel by viewModels<AuthHostViewModel>()

    var softInputHelper: SoftInputHelper? = null
        private set

    private var handlingBiometricPrompt: Boolean = false

    @SwipeBackDirection
    override fun swipeBackDirection(): Int = SwipeBackDirection.BOTTOM

    override fun initView(savedInstanceState: Bundle?) {
        val pt = DisplayInfoUtils.getInstance().statusBarHeight +
            resources.getDimensionPixelSize(R.dimen.action_bar_height)
        binding.rlInput.setPadding(0, pt, 0, 0)
        softInputHelper = SoftInputHelper.attach(this).moveBy(binding.rlInput).moveWithScroll()

        val adapter = FixedFragmentPagerAdapter(supportFragmentManager)
        binding.vp.adapter = adapter
        adapter.setFragmentList(LoginFragment.create(), RegisterFragment.create())
    }

    override fun observeState() {
        collectWhenStarted(hostViewModel.commands) { command ->
            when (command) {
                AuthHostCommand.SwitchToLogin -> binding.vp.currentItem = 0
                AuthHostCommand.SwitchToRegister -> binding.vp.currentItem = 1
                is AuthHostCommand.EyeAnim -> doEyeAnim(command.close)
                is AuthHostCommand.OnPasswordAuthSuccess -> {
                    handlePasswordAuthSuccess(command.username, command.password)
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            binding.lav.randomBlink()
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(
            R.anim.swipeback_activity_close_alpha_in,
            R.anim.swipeback_activity_close_bottom_out,
        )
    }

    private fun doEyeAnim(close: Boolean) {
        if (close) {
            binding.lav.close(null)
        } else {
            binding.lav.open {
                if (!isFinishing && !isDestroyed) {
                    binding.lav.randomBlink()
                }
            }
        }
    }

    private fun handlePasswordAuthSuccess(username: String, password: String) {
        if (handlingBiometricPrompt) return
        val authManager = appContainer.authManager
        if (authManager.getBiometricStatus() != BiometricStatus.AVAILABLE) {
            finish()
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
            val activity = findActivity(context)
            val intent = Intent(context, AuthActivity::class.java).apply {
                if (activity == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            @Suppress("DEPRECATION")
            activity?.overridePendingTransition(
                R.anim.swipeback_activity_open_bottom_in,
                R.anim.swipeback_activity_open_alpha_out,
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
