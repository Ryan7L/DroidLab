package com.ryan.wanandroid.module.main.view

import com.ryan.droidlab.core.base.BaseView
import per.goweii.rxhttp.request.base.BaseBean

interface ShareArticleView : BaseView {
    fun shareArticleSuccess(code: Int, data: BaseBean)
    fun shareArticleFailed(code: Int, msg: String)
}