package com.ryan.wanandroid.module.login.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.login.model.UserEntity

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
interface LoginView : BaseView {
    fun loginSuccess(code: Int, data: UserEntity, username: String, password: String, isBiometric: Boolean)
    fun loginFailed(code: Int, msg: String)
}