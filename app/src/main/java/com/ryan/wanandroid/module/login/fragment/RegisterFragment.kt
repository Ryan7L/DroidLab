package com.ryan.wanandroid.module.login.fragment

import android.content.Context
import android.os.Bundle
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.InputMethodUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.FragmentRegisterBinding
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.module.login.activity.AuthActivity
import com.ryan.wanandroid.module.login.model.UserEntity
import com.ryan.wanandroid.module.login.presenter.RegisterPresenter
import com.ryan.wanandroid.module.login.view.RegisterView
import com.ryan.wanandroid.widget.PasswordInputView

/**
 * @author CuiZhen
 * @date 2019/5/16
 * GitHub: https://github.com/goweii
 */
class RegisterFragment : BaseFragment<RegisterPresenter, FragmentRegisterBinding>(), RegisterView {

    companion object {
        fun create() = RegisterFragment()
    }

    private lateinit var mActivity: AuthActivity

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentRegisterBinding.inflate(inflater, container, false)

    override fun initPresenter() = RegisterPresenter()

    override fun onAttach(context: Context) {
        super.onAttach(context)
        mActivity = context as AuthActivity
    }

    override fun initView() {
        binding.llGoLogin.setOnClickListener(this)
        binding.svRegister.setOnClickListener(this)
        binding.pivRegisterPassword.setOnPwdFocusChangedListener { focus ->
            mActivity.doEyeAnim(
                focus
            )
        }
        binding.pivRegisterPasswordAgain.setOnPwdFocusChangedListener { focus ->
            mActivity.doEyeAnim(
                focus
            )
        }
    }

    override fun loadData() {}

    @Suppress("DEPRECATION")
    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        mActivity.getSoftInputHelper().moveWith(
            binding.svRegister,
            binding.pivRegisterAccount.editText,
            binding.pivRegisterPassword.editText,
            binding.pivRegisterPasswordAgain.editText
        )
    }

    override fun onClick(v: View) {
        super.onClick(v)
    }

    override fun onClick1(v: View): Boolean {
        return when (v.id) {
            R.id.ll_go_login -> {
                mActivity.changeToLogin()
                true
            }
            R.id.sv_register -> {
                InputMethodUtils.hide(binding.svRegister)
                register()
                true
            }
            else -> false
        }
    }

    private fun register() {
        val password = binding.pivRegisterPassword.text
        val repassword = binding.pivRegisterPasswordAgain.text
        if (!TextUtils.equals(password, repassword)) {
            ToastMaker.showShort(getString(R.string.make_sure_that_the_password_is_the_same_for_the_two_times))
            return
        }
        val username = binding.pivRegisterAccount.text
        presenter.register(username, password, repassword)
    }

    override fun registerSuccess(code: Int, data: UserEntity, username: String, password: String) {
        LoginEvent(true).post()
        mActivity.tryOpenLoginByBiometric(username, password)
        // finish()
    }

    override fun registerFailed(code: Int, msg: String) {
        ToastMaker.showShort(msg)
    }
}