package com.ryan.wanandroid.module.mine.presenter

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import com.ryan.droidlab.core.base.BasePresenter
import per.goweii.rxhttp.request.exception.ExceptionHandle
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.ListBean
import com.ryan.wanandroid.module.mine.model.MessageBean
import com.ryan.wanandroid.module.mine.model.MineRequest
import com.ryan.wanandroid.module.mine.view.MessageUnreadView

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class MessageUnreadPresenter : BasePresenter<MessageUnreadView>(), CoroutineScope by MainScope() {

    fun getMessageUnreadList(page: Int) {
        addToRxLife(MineRequest.getMessageUnreadList(page, object : RequestListener<ListBean<MessageBean>> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: ListBean<MessageBean>) {
                if (isAttach) {
                    baseView.getMessageUnreadListSuccess(code, data)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) {
                    baseView.getMessageUnreadListFail(code, msg)
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

}