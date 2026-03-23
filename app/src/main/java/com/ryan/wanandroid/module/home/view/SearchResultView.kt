package com.ryan.wanandroid.module.home.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.ArticleListBean

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
interface SearchResultView : BaseView {
    fun searchSuccess(code: Int, data: ArticleListBean)
    fun searchFailed(code: Int, msg: String)
}