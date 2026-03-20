package com.ryan.wanandroid.module.mine.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.ListBean
import com.ryan.wanandroid.module.mine.model.MessageBean

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
interface MessageUnreadView : BaseView {
    fun getMessageUnreadListSuccess(code: Int, data: ListBean<MessageBean>)
    fun getMessageUnreadListFail(code: Int, msg: String)
}