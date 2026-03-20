package com.ryan.wanandroid.module.book.contract

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.core.base.BaseView
import per.goweii.rxhttp.request.exception.ExceptionHandle
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.book.model.BookBean
import com.ryan.wanandroid.module.book.model.BookRequest

interface BookView : BaseView {
    fun getBookListSuccess(list: List<BookBean>)
    fun getBookListFailed()
}

class BookPresenter : BasePresenter<BookView>() {
    fun getList() {
        BookRequest.getBookList(rxLife, object : RequestListener<List<BookBean>> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: List<BookBean>) {
                if (isAttach) {
                    baseView.getBookListSuccess(data)
                }
            }

            override fun onFailed(code: Int, msg: String?) {
                if (isAttach) {
                    baseView.getBookListFailed()
                }
            }

            override fun onError(handle: ExceptionHandle?) {
            }

            override fun onFinish() {
            }
        })
    }
}