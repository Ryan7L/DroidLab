package com.ryan.wanandroid.module.home.presenter

import androidx.annotation.IntRange
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.home.model.HomeRequest
import com.ryan.wanandroid.module.home.view.SearchResultView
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
class SearchResultPresenter : BasePresenter<SearchResultView>() {

    fun search(@IntRange(from = 0) page: Int, key: String) {
        HomeRequest.search(rxLife, page, key, object : RequestListener<ArticleListBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: ArticleListBean) {
                if (isAttach) baseView.searchSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.searchFailed(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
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