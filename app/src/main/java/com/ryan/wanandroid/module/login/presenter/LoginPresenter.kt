package com.ryan.wanandroid.module.login.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.login.model.LoginBean
import com.ryan.wanandroid.module.login.model.LoginRequest
import com.ryan.wanandroid.module.login.view.LoginView
import com.ryan.wanandroid.utils.UserUtils
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
class LoginPresenter : BasePresenter<LoginView>() {

    fun login(username: String, password: String, isBiometric: Boolean) {
        addToRxLife(LoginRequest.login(username, password, object : RequestListener<LoginBean> {
            override fun onStart() {
                showLoadingDialog()
            }

            override fun onSuccess(code: Int, data: LoginBean) {
                UserUtils.getInstance().login(data)
                if (isAttach) {
                    baseView.loginSuccess(0, UserUtils.getInstance().loginUser, username, password, isBiometric)
                }
                dismissLoadingDialog()
            }

            override fun onFailed(code: Int, msg: String) {
                UserUtils.getInstance().logout()
                if (isAttach) {
                    baseView.loginFailed(code, msg)
                }
                dismissLoadingDialog()
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }
}