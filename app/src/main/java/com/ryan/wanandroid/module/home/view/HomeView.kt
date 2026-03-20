package com.ryan.wanandroid.module.home.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.home.model.BannerBean
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean

/**
 * @author CuiZhen
 */
interface HomeView : BaseView {
    fun allFail()
    fun getBannerSuccess(code: Int, data: List<BannerBean>)
    fun getBannerFail(code: Int, msg: String)
    fun getArticleListSuccess(code: Int, data: ArticleListBean)
    fun getArticleListFailed(code: Int, msg: String)
    fun getTopArticleListSuccess(code: Int, data: List<ArticleBean>)
    fun getTopArticleListFailed(code: Int, msg: String)
}