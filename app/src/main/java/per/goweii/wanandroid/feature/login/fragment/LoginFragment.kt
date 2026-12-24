package per.goweii.wanandroid.feature.login.fragment

import android.os.Bundle
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.ui.dialog.LoadingDialog
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.InputMethodUtils
import per.goweii.wanandroid.databinding.FragmentLoginBinding
import per.goweii.wanandroid.feature.login.activity.AuthActivity
import per.goweii.wanandroid.feature.login.viewmodel.AuthHostViewModel
import per.goweii.wanandroid.feature.login.viewmodel.LoginUiEvent
import per.goweii.wanandroid.feature.login.viewmodel.LoginViewModel

/**
 * 账号密码登录 Fragment（Kotlin + MVVM + AuthManager，完整保留原版表单布局与交互动效）。
 */
class LoginFragment :
    BaseBindingFragment<FragmentLoginBinding>(FragmentLoginBinding::inflate) {

    private val hostViewModel by activityViewModels<AuthHostViewModel>()
    private val viewModel by viewModels<LoginViewModel> {
        viewModelFactory { LoginViewModel(appContainer.authManager) }
    }

    private var loadingDialog: LoadingDialog? = null

    override fun initView(savedInstanceState: Bundle?) {
        binding.llGoRegister.setOnClickListener {
            hostViewModel.switchToRegister()
        }
        binding.svLogin.setOnClickListener {
            InputMethodUtils.hide(binding.svLogin)
            val username = binding.pivLoginAccount.text
            val password = binding.pivLoginPassword.text
            viewModel.login(username, password)
        }
        binding.pivLoginPassword.setOnPwdFocusChangedListener { focus ->
            hostViewModel.doEyeAnim(focus)
        }
        (activity as? AuthActivity)?.softInputHelper?.moveWith(
            binding.svLogin,
            binding.pivLoginAccount.editText,
            binding.pivLoginPassword.editText,
        )
    }

    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            if (state.isSubmitting) {
                showLoadingDialog()
            } else {
                dismissLoadingDialog()
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is LoginUiEvent.Success -> {
                    hostViewModel.notifyPasswordAuthSuccess(event.username, event.password)
                }

                is LoginUiEvent.Error -> {
                    ToastMaker.showShort(event.message)
                }
            }
        }
    }

    private fun showLoadingDialog() {
        val ctx = context ?: return
        if (loadingDialog == null) {
            loadingDialog = LoadingDialog.with(ctx)
        }
        loadingDialog?.show()
    }

    private fun dismissLoadingDialog() {
        loadingDialog?.dismiss()
    }

    override fun onDestroyView() {
        loadingDialog?.clear()
        loadingDialog = null
        super.onDestroyView()
    }

    companion object {
        @JvmStatic
        fun create(): LoginFragment = LoginFragment()
    }
}
