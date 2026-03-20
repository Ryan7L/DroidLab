package com.ryan.wanandroid.module.wxarticle.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.ArticleListBean

interface WxArticleView : BaseView {

    fun getWxArticleListSuccess(code: Int, data: ArticleListBean)

    fun getWxArticleListFailed(code: Int, msg: String?)

    fun getWxArticleListSearchSuccess(code: Int, data: ArticleListBean)

    fun getWxArticleListSearchFailed(code: Int, msg: String?)
}