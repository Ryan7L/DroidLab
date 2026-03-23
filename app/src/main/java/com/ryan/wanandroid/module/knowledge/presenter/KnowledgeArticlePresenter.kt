package com.ryan.wanandroid.module.knowledge.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestCallback
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.knowledge.model.KnowledgeRequest
import com.ryan.wanandroid.module.knowledge.view.KnowledgeArticleView
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.widget.CollectView
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
class KnowledgeArticlePresenter : BasePresenter<KnowledgeArticleView>() {

    fun getKnowledgeArticleListCache(id: Int, page: Int) {
        KnowledgeRequest.getKnowledgeArticleListCache(id, page, object : RequestCallback<ArticleListBean>() {
            override fun onSuccess(code: Int, data: ArticleListBean) {
                if (isAttach) baseView.getKnowledgeArticleListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {}
        })
    }

    fun getKnowledgeArticleList(id: Int, page: Int, refresh: Boolean) {
        KnowledgeRequest.getKnowledgeArticleList(rxLife, refresh, id, page, object : RequestCallback<ArticleListBean>() {
            override fun onSuccess(code: Int, data: ArticleListBean) {
                if (isAttach) baseView.getKnowledgeArticleListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.getKnowledgeArticleListFail(code, msg)
            }
        })
    }

    fun collect(item: ArticleBean, v: CollectView) {
        addToRxLife(MainRequest.collectArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                item.setCollect(true)
                if (!v.isChecked) v.toggle()
                CollectionEvent.postCollectWithArticleId(item.id)
            }

            override fun onFailed(code: Int, msg: String) {
                if (v.isChecked) v.toggle()
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }

    fun uncollect(item: ArticleBean, v: CollectView) {
        addToRxLife(MainRequest.uncollectArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                item.setCollect(false)
                if (v.isChecked) v.toggle()
                CollectionEvent.postUnCollectWithArticleId(item.id)
            }

            override fun onFailed(code: Int, msg: String) {
                if (!v.isChecked) v.toggle()
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }
}