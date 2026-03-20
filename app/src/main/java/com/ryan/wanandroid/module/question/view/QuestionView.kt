package com.ryan.wanandroid.module.question.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.ArticleListBean

/**
 * @author CuiZhen
 * @date 2020/3/25
 */
interface QuestionView : BaseView {
    fun getQuestionListSuccess(code: Int, data: ArticleListBean)
    fun getQuestionListFail(code: Int, msg: String)
}