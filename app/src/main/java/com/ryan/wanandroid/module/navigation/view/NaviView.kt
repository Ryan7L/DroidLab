package com.ryan.wanandroid.module.navigation.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.navigation.model.NaviBean

interface NaviView : BaseView {
    fun getNaviListSuccess(code: Int, data: List<NaviBean>)
    fun getNaviListFail(code: Int, msg: String)
}