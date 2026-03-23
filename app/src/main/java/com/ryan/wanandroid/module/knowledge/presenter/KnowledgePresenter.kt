package com.ryan.wanandroid.module.knowledge.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.knowledge.model.KnowledgeRequest
import com.ryan.wanandroid.module.knowledge.view.KnowledgeView
import com.ryan.wanandroid.module.main.model.ChapterBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
class KnowledgePresenter : BasePresenter<KnowledgeView>() {

    fun getKnowledgeListCache() {
        KnowledgeRequest.getKnowledgeListCache(object : RequestListener<List<ChapterBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<ChapterBean>) {
                if (isAttach) baseView.getKnowledgeListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {}

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getKnowledgeList() {
        KnowledgeRequest.getKnowledgeList(rxLife, object : RequestListener<List<ChapterBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<ChapterBean>) {
                if (isAttach) baseView.getKnowledgeListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.getKnowledgeListFail(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getKnowledgeListCacheAndNet() {
        KnowledgeRequest.getKnowledgeListCacheAndNet(rxLife, object : RequestListener<List<ChapterBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<ChapterBean>) {
                if (isAttach) baseView.getKnowledgeListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.getKnowledgeListFail(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }
}