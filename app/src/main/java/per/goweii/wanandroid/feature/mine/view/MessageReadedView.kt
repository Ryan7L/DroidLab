package per.goweii.wanandroid.feature.mine.view

import per.goweii.wanandroid.core.base.BaseView
import per.goweii.wanandroid.feature.main.model.ListBean
import per.goweii.wanandroid.feature.mine.model.MessageBean

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
interface MessageReadedView : BaseView {
    fun getMessageReadListSuccess(code: Int, data: ListBean<MessageBean>)
    fun getMessageReadListFail(code: Int, msg: String)
    fun deleteMessageSuccess(code: Int, data: MessageBean)
    fun deleteMessageFail(code: Int, msg: String)
}