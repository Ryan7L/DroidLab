package per.goweii.wanandroid.feature.login.fragment

import android.os.Bundle
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.dialog.LoadingDialog
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.InputMethodUtils
import per.goweii.wanandroid.databinding.FragmentRegisterBinding
import per.goweii.wanandroid.feature.login.activity.AuthActivity
import per.goweii.wanandroid.feature.login.viewmodel.AuthHostViewModel
import per.goweii.wanandroid.feature.login.viewmodel.RegisterUiEvent
import per.goweii.wanandroid.feature.login.viewmodel.RegisterViewModel

/**
 * 账号注册 Fragment（Kotlin + MVVM + AuthManager，完整保留原版表单布局与交互动效）。
 */
class RegisterFragment :
    BaseBindingFragment<FragmentRegisterBinding>(FragmentRegisterBinding::inflate) {

    private val hostViewModel by activityViewModels<AuthHostViewModel>()
    private val viewModel by viewModels<RegisterViewModel> {
        viewModelFactory { RegisterViewModel(appContainer.authManager) }
    }

    private var loadingDialog: LoadingDialog? = null

    override fun initView(savedInstanceState: Bundle?) {
        binding.llGoLogin.setOnClickListener {
            hostViewModel.switchToLogin()
        }
        binding.svRegister.setOnClickListener {
            InputMethodUtils.hide(binding.svRegister)
            val username = binding.pivRegisterAccount.text
            val password = binding.pivRegisterPassword.text
            val repassword = binding.pivRegisterPasswordAgain.text
            if (password != repassword) {
                ToastMaker.showShort(getString(R.string.make_sure_that_the_password_is_the_same_for_the_two_times))
                return@setOnClickListener
            }
            viewModel.register(username, password, repassword)
        }
        binding.pivRegisterPassword.setOnPwdFocusChangedListener { focus ->
            hostViewModel.doEyeAnim(focus)
        }
        binding.pivRegisterPasswordAgain.setOnPwdFocusChangedListener { focus ->
            hostViewModel.doEyeAnim(focus)
        }
        (activity as? AuthActivity)?.softInputHelper?.moveWith(
            binding.svRegister,
            binding.pivRegisterAccount.editText,
            binding.pivRegisterPassword.editText,
            binding.pivRegisterPasswordAgain.editText,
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
                is RegisterUiEvent.Success -> {
                    hostViewModel.notifyPasswordAuthSuccess(event.username, event.password)
                }

                is RegisterUiEvent.Error -> {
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
        fun create(): RegisterFragment = RegisterFragment()
    }
}
