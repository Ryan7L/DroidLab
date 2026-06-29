package com.ryan.wanandroid.module.login.ui.fragment

import android.content.Context
import android.os.Bundle
import android.view.View
import androidx.fragment.app.activityViewModels
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.utils.ext.collectIn
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.FragmentLoginBinding
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.module.login.ui.activity.AuthActivity
import com.ryan.wanandroid.module.login.vm.AuthResult
import com.ryan.wanandroid.module.login.vm.AuthViewModel
import com.ryan.wanandroid.utils.InputMethodUtils
import kotlinx.coroutines.CoroutineScope

/**
 * @author CuiZhen
 * @date 2019/5/16
 * GitHub: https://github.com/goweii
 */
class LoginFragment : BaseMvvmFragment() {
    override val vb: FragmentLoginBinding by viewBinding(FragmentLoginBinding::inflate)
    override val vm: AuthViewModel by activityViewModels()

    companion object {
        fun create() = LoginFragment()
    }

    private lateinit var mActivity: AuthActivity


    override fun onAttach(context: Context) {
        super.onAttach(context)
        mActivity = context as AuthActivity
    }

    override fun initViews() {
        vb.llGoRegister.setOnClickListener(this)
        vb.svLogin.setOnClickListener(this)
        vb.pivLoginPassword.setOnPwdFocusChangedListener { focus -> mActivity.doEyeAnim(focus) }
    }

    override fun loadData() {}

    @Suppress("DEPRECATION")
    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        mActivity.getSoftInputHelper().moveWith(
            vb.svLogin, vb.pivLoginAccount.editText, vb.pivLoginPassword.editText
        )
    }

    override fun interceptClick(v: View?): Boolean {
        return when (v?.id) {
            R.id.ll_go_register -> {
                mActivity.changeToRegister()
                true
            }

            R.id.sv_login -> {
                InputMethodUtils.hide(vb.svLogin)
                val userName = vb.pivLoginAccount.text
                val password = vb.pivLoginPassword.text
                vm.login(userName, password, false)
                true
            }

            else -> false
        }
    }


    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.loginState.collectIn(scope) {
            it?.onSuccess { data ->
                loginSuccess(data)
            }?.onFailure { e ->
                loginFailed(e.message ?: "未知错误")
            }
        }
    }

    fun loginByBiometric(username: String, password: String) {
        vm.login(username, password, true)
    }

    private fun loginSuccess(data: AuthResult) {
        LoginEvent(true).post()
        if (data.isBiometric) {
            finish()
        } else {
            mActivity.tryOpenLoginByBiometric(data.userName, data.pwd)
        }
    }

    private fun loginFailed(msg: String) {
        ToastMaker.showShort(msg)
    }
}