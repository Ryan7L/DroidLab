package per.goweii.wanandroid.feature.question.view

import per.goweii.wanandroid.core.base.BaseView
import per.goweii.wanandroid.feature.main.model.ArticleListBean

/**
 * @author CuiZhen
 * @date 2020/3/25
 */
interface QuestionView : BaseView {
    fun getQuestionListSuccess(code: Int, data: ArticleListBean)
    fun getQuestionListFail(code: Int, msg: String)
}