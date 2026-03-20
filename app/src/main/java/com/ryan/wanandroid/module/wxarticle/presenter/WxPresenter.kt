package com.ryan.wanandroid.module.wxarticle.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.module.wxarticle.model.WxRequest
import com.ryan.wanandroid.module.wxarticle.view.WxView
import per.goweii.rxhttp.request.exception.ExceptionHandle

class WxPresenter : BasePresenter<WxView>() {

    fun getWxArticleChapters() {
        WxRequest.getWxArticleChapters(rxLife, object : RequestListener<List<ChapterBean>> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: List<ChapterBean>) {
                if (isAttach) {
                    baseView.getWxArticleChaptersSuccess(code, data)
                }
            }

            override fun onFailed(code: Int, msg: String?) {
                if (isAttach) {
                    baseView.getWxArticleChaptersFailed(code, msg)
                }
            }

            override fun onError(handle: ExceptionHandle?) {

            }

            override fun onFinish() {

            }
        })
    }
}