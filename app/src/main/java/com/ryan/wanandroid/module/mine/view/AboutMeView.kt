package com.ryan.wanandroid.module.mine.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.mine.model.AboutMeBean

interface AboutMeView : BaseView {
    fun getAboutMeSuccess(code: Int, data: AboutMeBean)
    fun getAboutMeFailed(code: Int, msg: String)
}