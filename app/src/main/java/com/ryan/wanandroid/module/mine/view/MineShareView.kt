package com.ryan.wanandroid.module.mine.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.ArticleListBean

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
interface MineShareView : BaseView {
    fun getMineShareArticleListSuccess(code: Int, data: ArticleListBean)
    fun getMineShareArticleListFailed(code: Int, msg: String)
}