package com.ryan.wanandroid.module.login.ui.fragment

import android.content.Context
import android.os.Bundle
import android.text.TextUtils
import android.view.View
import androidx.fragment.app.activityViewModels
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.utils.ext.collectIn
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.FragmentRegisterBinding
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
class RegisterFragment : BaseMvvmFragment() {
    override val vb: FragmentRegisterBinding by viewBinding(FragmentRegisterBinding::inflate)
    override val vm: AuthViewModel by activityViewModels()


    companion object {
        fun create() = RegisterFragment()
    }

    private lateinit var mActivity: AuthActivity


    override fun onAttach(context: Context) {
        super.onAttach(context)
        mActivity = context as AuthActivity
    }

    override fun initViews() {
        vb.llGoLogin.setOnClickListener(this)
        vb.svRegister.setOnClickListener(this)
        vb.pivRegisterPassword.setOnPwdFocusChangedListener { focus ->
            mActivity.doEyeAnim(
                focus
            )
        }
        vb.pivRegisterPasswordAgain.setOnPwdFocusChangedListener { focus ->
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
            vb.svRegister,
            vb.pivRegisterAccount.editText,
            vb.pivRegisterPassword.editText,
            vb.pivRegisterPasswordAgain.editText
        )
    }

    override fun interceptClick(v: View?): Boolean {
        return when (v?.id) {
            R.id.ll_go_login -> {
                mActivity.changeToLogin()
                true
            }

            R.id.sv_register -> {
                InputMethodUtils.hide(vb.svRegister)
                register()
                true
            }

            else -> false
        }
    }


    private fun register() {
        val password = vb.pivRegisterPassword.text
        val repassword = vb.pivRegisterPasswordAgain.text
        if (!TextUtils.equals(password, repassword)) {
            ToastMaker.showShort(getString(R.string.make_sure_that_the_password_is_the_same_for_the_two_times))
            return
        }
        val username = vb.pivRegisterAccount.text
        vm.register(username, password, repassword)
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.registerState.collectIn(scope) {
            it?.onSuccess { data ->
                registerSuccess(data)
            }?.onFailure { e ->
                registerFailed(e.message ?: "未知错误")
            }
        }
    }

    private fun registerSuccess(data: AuthResult) {
        LoginEvent(true).post()
        mActivity.tryOpenLoginByBiometric(data.userName, data.pwd)
        // finish()
    }

    private fun registerFailed(msg: String) {
        ToastMaker.showShort(msg)
    }
}