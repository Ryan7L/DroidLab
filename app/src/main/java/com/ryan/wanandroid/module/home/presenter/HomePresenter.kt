package com.ryan.wanandroid.module.home.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.home.model.BannerBean
import com.ryan.wanandroid.module.home.model.HomeRequest
import com.ryan.wanandroid.module.home.view.HomeView
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.widget.CollectView
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class HomePresenter : BasePresenter<HomeView>() {

    private var isGetBannerSuccess = false
    private var isGetArticleListSuccess = false
    private var isGetTopArticleListSuccess = false

    private fun isAllFailed() {
        if (!isGetBannerSuccess && !isGetArticleListSuccess && !isGetTopArticleListSuccess) {
            if (isAttach) {
                baseView?.allFail()
            }
        }
    }

    fun getBanner() {
        HomeRequest.getBanner(rxLife, object : RequestListener<List<BannerBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<BannerBean>) {
                isGetBannerSuccess = true
                if (isAttach) {
                    baseView?.getBannerSuccess(code, data)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                baseView?.getBannerFail(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {
                isAllFailed()
            }
        })
    }

    fun getArticleList(page: Int, refresh: Boolean) {
        HomeRequest.getArticleList(rxLife, refresh, page,
            object : RequestListener<ArticleListBean> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: ArticleListBean) {
                    isGetArticleListSuccess = true
                    baseView?.getArticleListSuccess(code, data)
                }

                override fun onFailed(code: Int, msg: String) {
                    baseView?.getArticleListFailed(code, msg)
                }

                override fun onError(handle: ExceptionHandle) {}

                override fun onFinish() {
                    isAllFailed()
                }
            })
    }

    fun getTopArticleList(refresh: Boolean) {
        HomeRequest.getTopArticleList(rxLife, refresh,
            object : RequestListener<List<ArticleBean>> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: List<ArticleBean>) {
                    isGetTopArticleListSuccess = true
                    baseView?.getTopArticleListSuccess(code, data)
                }

                override fun onFailed(code: Int, msg: String) {
                    baseView?.getTopArticleListFailed(code, msg)
                }

                override fun onError(handle: ExceptionHandle) {}

                override fun onFinish() {
                    isAllFailed()
                }
            })
    }

    fun collect(item: ArticleBean, v: CollectView) {
        addToRxLife(
            MainRequest.collectArticle(item.id,
                object : RequestListener<BaseBean> {

                    override fun onStart() {}

                    override fun onSuccess(code: Int, data: BaseBean?) {
                        item.isCollect = true
                        if (!v.isChecked) v.toggle()
                        CollectionEvent.postCollectWithArticleId(item.id)
                    }

                    override fun onFailed(code: Int, msg: String) {
                        if (v.isChecked) v.toggle()
                    }

                    override fun onError(handle: ExceptionHandle) {}

                    override fun onFinish() {}
                })
        )
    }

    fun uncollect(item: ArticleBean, v: CollectView) {
        addToRxLife(
            MainRequest.uncollectArticle(item.id,
                object : RequestListener<BaseBean> {

                    override fun onStart() {}

                    override fun onSuccess(code: Int, data: BaseBean) {
                        item.isCollect = false
                        if (v.isChecked) v.toggle()
                        CollectionEvent.postUnCollectWithArticleId(item.id)
                    }

                    override fun onFailed(code: Int, msg: String) {
                        if (!v.isChecked) v.toggle()
                    }

                    override fun onError(handle: ExceptionHandle) {}

                    override fun onFinish() {}
                })
        )
    }
}