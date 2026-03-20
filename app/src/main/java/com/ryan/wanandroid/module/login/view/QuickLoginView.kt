package com.ryan.wanandroid.module.login.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.login.model.UserEntity

interface QuickLoginView : BaseView {
    fun loginSuccess(code: Int, data: UserEntity)
    fun loginFailed(code: Int, msg: String?)
}