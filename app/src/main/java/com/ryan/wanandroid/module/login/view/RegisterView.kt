package com.ryan.wanandroid.module.login.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.login.model.UserEntity

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
interface RegisterView : BaseView {
    fun registerSuccess(code: Int, data: UserEntity, username: String, password: String)
    fun registerFailed(code: Int, msg: String)
}