package com.ryan.wanandroid.module.project.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.ArticleListBean

interface ProjectArticleView : BaseView {

    fun getProjectArticleListSuccess(code: Int, data: ArticleListBean)

    fun getProjectArticleListFailed(code: Int, msg: String?)
}