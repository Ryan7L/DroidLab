package com.ryan.wanandroid.module.login.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.login.model.LoginBean
import com.ryan.wanandroid.module.login.model.LoginRequest
import com.ryan.wanandroid.module.login.view.RegisterView
import com.ryan.wanandroid.utils.UserUtils
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
class RegisterPresenter : BasePresenter<RegisterView>() {

    fun register(username: String, password: String, repassword: String) {
        addToRxLife(LoginRequest.register(username, password, repassword, object : RequestListener<LoginBean> {
            override fun onStart() {
                showLoadingDialog()
            }

            override fun onSuccess(code: Int, data: LoginBean) {
                UserUtils.getInstance().login(data)
                if (isAttach) {
                    baseView.registerSuccess(0, UserUtils.getInstance().loginUser, username, password)
                }
                dismissLoadingDialog()
            }

            override fun onFailed(code: Int, msg: String) {
                UserUtils.getInstance().logout()
                if (isAttach) {
                    baseView.registerFailed(code, msg)
                }
                dismissLoadingDialog()
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }
}