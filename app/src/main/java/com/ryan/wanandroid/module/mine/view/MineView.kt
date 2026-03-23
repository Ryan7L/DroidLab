package com.ryan.wanandroid.module.mine.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.mine.model.UserInfoBean

interface MineView : BaseView {
    fun getUserInfoSuccess(code: Int, coin: UserInfoBean)
    fun getUserInfoFail(code: Int, msg: String)
    fun getMessageUnreadCountSuccess(count: Int)
}