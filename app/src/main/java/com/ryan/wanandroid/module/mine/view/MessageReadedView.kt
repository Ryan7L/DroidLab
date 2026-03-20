package com.ryan.wanandroid.module.mine.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.ListBean
import com.ryan.wanandroid.module.mine.model.MessageBean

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