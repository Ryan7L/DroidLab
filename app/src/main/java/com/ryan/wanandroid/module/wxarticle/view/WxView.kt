package com.ryan.wanandroid.module.wxarticle.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.ChapterBean

interface WxView: BaseView {
    fun getWxArticleChaptersSuccess(code: Int, data: List<ChapterBean>)

    fun getWxArticleChaptersFailed(code: Int, msg: String?)
}