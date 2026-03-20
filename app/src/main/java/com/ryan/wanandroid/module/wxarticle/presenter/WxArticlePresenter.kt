package com.ryan.wanandroid.module.wxarticle.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.wxarticle.model.WxRequest
import com.ryan.wanandroid.module.wxarticle.view.WxArticleView
import com.ryan.wanandroid.widget.CollectView
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class WxArticlePresenter : BasePresenter<WxArticleView>() {

    fun getWxArticleListCache(id: Int, page: Int) {
        WxRequest.getWxArticleListCache(id, page, object : RequestListener<ArticleListBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: ArticleListBean) {
                if (isAttach) {
                    baseView?.getWxArticleListSuccess(code, data)
                }
            }

            override fun onFailed(code: Int, msg: String?) {}

            override fun onError(handle: ExceptionHandle?) {}

            override fun onFinish() {}
        })
    }

    fun getWxArticleList(id: Int, page: Int, refresh: Boolean) {
        WxRequest.getWxArticleList(rxLife, refresh, id, page,
            object : RequestListener<ArticleListBean> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: ArticleListBean) {
                    if (isAttach) {
                        baseView?.getWxArticleListSuccess(code, data)
                    }
                }

                override fun onFailed(code: Int, msg: String?) {
                    if (isAttach) {
                        baseView?.getWxArticleListFailed(code, msg)
                    }
                }

                override fun onError(handle: ExceptionHandle?) {}

                override fun onFinish() {}
            })
    }

    fun getWxArticleListSearch(id: Int, page: Int, key: String, refresh: Boolean) {
        WxRequest.getWxArticleList(rxLife, refresh, id, page, key,
            object : RequestListener<ArticleListBean> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: ArticleListBean) {
                    if (isAttach) {
                        baseView?.getWxArticleListSearchSuccess(code, data)
                    }
                }

                override fun onFailed(code: Int, msg: String?) {
                    if (isAttach) {
                        baseView?.getWxArticleListSearchFailed(code, msg)
                    }
                }

                override fun onError(handle: ExceptionHandle?) {}

                override fun onFinish() {}
            })
    }

    fun collect(item: ArticleBean, v: CollectView) {
        addToRxLife(
            MainRequest.collectArticle(item.id, object : RequestListener<BaseBean> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: BaseBean) {
                    item.isCollect = true

                    if (!v.isChecked) {
                        v.toggle()
                    }

                    CollectionEvent.postCollectWithArticleId(item.id)
                }

                override fun onFailed(code: Int, msg: String?) {
                    if (v.isChecked) {
                        v.toggle()
                    }
                }

                override fun onError(handle: ExceptionHandle?) {}

                override fun onFinish() {}
            })
        )
    }

    fun uncollect(item: ArticleBean, v: CollectView) {
        addToRxLife(
            MainRequest.uncollectArticle(item.id, object : RequestListener<BaseBean> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: BaseBean) {
                    item.isCollect = false

                    if (v.isChecked) {
                        v.toggle()
                    }

                    CollectionEvent.postUnCollectWithArticleId(item.id)
                }

                override fun onFailed(code: Int, msg: String?) {
                    if (!v.isChecked) {
                        v.toggle()
                    }
                }

                override fun onError(handle: ExceptionHandle?) {}

                override fun onFinish() {}
            })
        )
    }
}