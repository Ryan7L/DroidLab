package com.ryan.wanandroid.module.mine.presenter

import com.google.gson.stream.MalformedJsonException
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.http.WanApi
import com.ryan.wanandroid.module.main.model.ListBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.mine.model.MessageBean
import com.ryan.wanandroid.module.mine.model.MineRequest
import com.ryan.wanandroid.module.mine.view.MessageReadedView
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class MessageReadedPresenter : BasePresenter<MessageReadedView>() {

    fun getMessageReadList(page: Int) {
        addToRxLife(MineRequest.getMessageReadList(page, object : RequestListener<ListBean<MessageBean>> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: ListBean<MessageBean>) {
                if (isAttach) {
                    baseView.getMessageReadListSuccess(code, data)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) {
                    baseView.getMessageReadListFail(code, msg)
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

    fun delete(item: MessageBean) {

        addToRxLife(MineRequest.deleteMessage(item.id, object : RequestListener<Any> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: Any) {
                if (isAttach) {
                    baseView.deleteMessageSuccess(code, item)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) {
                    baseView.deleteMessageFail(code, msg)
                }
            }

            override fun onError(handle: ExceptionHandle) {
                if (handle.exception is MalformedJsonException) {
                    if (isAttach) {
                        baseView.deleteMessageSuccess(WanApi.ApiCode.SUCCESS, item)
                    }
                }
            }

            override fun onFinish() {}
        }))
    }

}