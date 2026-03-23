package com.ryan.wanandroid.module.main.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.ArticleListBean

/**
 * @author CuiZhen
 * @date 2019/10/3
 * GitHub: https://github.com/goweii
 */
interface UserArticleView : BaseView {
    fun getUserArticleListSuccess(code: Int, data: ArticleListBean)
    fun getUserArticleListFailed(code: Int, msg: String)
}