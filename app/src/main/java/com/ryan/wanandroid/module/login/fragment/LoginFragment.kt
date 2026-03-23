package com.ryan.wanandroid.module.login.fragment

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.InputMethodUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.FragmentLoginBinding
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.module.login.activity.AuthActivity
import com.ryan.wanandroid.module.login.model.UserEntity
import com.ryan.wanandroid.module.login.presenter.LoginPresenter
import com.ryan.wanandroid.module.login.view.LoginView
import com.ryan.wanandroid.widget.PasswordInputView

/**
 * @author CuiZhen
 * @date 2019/5/16
 * GitHub: https://github.com/goweii
 */
class LoginFragment : BaseFragment<LoginPresenter, FragmentLoginBinding>(), LoginView {

    companion object {
        fun create() = LoginFragment()
    }

    private lateinit var mActivity: AuthActivity

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentLoginBinding.inflate(inflater, container, false)

    override fun initPresenter() = LoginPresenter()

    override fun onAttach(context: Context) {
        super.onAttach(context)
        mActivity = context as AuthActivity
    }

    override fun initView() {
        binding.llGoRegister.setOnClickListener(this)
        binding.svLogin.setOnClickListener(this)
        binding.pivLoginPassword.setOnPwdFocusChangedListener { focus -> mActivity.doEyeAnim(focus) }
    }

    override fun loadData() {}

    @Suppress("DEPRECATION")
    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        mActivity.getSoftInputHelper().moveWith(
            binding.svLogin,
            binding.pivLoginAccount.editText,
            binding.pivLoginPassword.editText
        )
    }

    override fun onClick(v: View) {
        super.onClick(v)
    }

    override fun onClick1(v: View): Boolean {
        return when (v.id) {
            R.id.ll_go_register -> {
                mActivity.changeToRegister()
                true
            }
            R.id.sv_login -> {
                InputMethodUtils.hide(binding.svLogin)
                val userName = binding.pivLoginAccount.text
                val password = binding.pivLoginPassword.text
                presenter.login(userName, password, false)
                true
            }
            else -> false
        }
    }

    fun loginByBiometric(username: String, password: String) {
        presenter.login(username, password, true)
    }

    override fun loginSuccess(code: Int, data: UserEntity, username: String, password: String, isBiometric: Boolean) {
        LoginEvent(true).post()
        if (isBiometric) {
            finish()
        } else {
            mActivity.tryOpenLoginByBiometric(username, password)
        }
    }

    override fun loginFailed(code: Int, msg: String) {
        ToastMaker.showShort(msg)
    }
}