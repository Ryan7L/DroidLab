package per.goweii.wanandroid.feature.login.view

import per.goweii.core.base.BaseView
import per.goweii.wanandroid.feature.login.model.UserEntity

interface QuickLoginView : BaseView {
    fun loginSuccess(code: Int, data: UserEntity)
    fun loginFailed(code: Int, msg: String?)
}