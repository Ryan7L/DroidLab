package com.ryan.wanandroid.module.mine.contract

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.login.model.UserEntity
import com.ryan.wanandroid.utils.UserUtils

/**
 * @author CuiZhen
 * @date 2020/5/27
 */
interface UserInfoView : BaseView {
    fun gotoLogin()
    fun mineInfoSuccess(userEntity: UserEntity)
}

class UserInfoPresenter : BasePresenter<UserInfoView>() {
    fun mineInfo() {
        if (!UserUtils.getInstance().isLogin) {
            if (isAttach) {
                baseView.gotoLogin()
            }
            return
        }
        UserUtils.getInstance().loginUser.let {
            if (isAttach) {
                baseView.mineInfoSuccess(it)
            }
        }
    }
}
