package com.ryan.wanandroid.module.wxarticle.vm

import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.common.widget.CollectView
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.wxarticle.model.WxRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class WxArticleViewModel: BaseViewModel() {

    private val _articleState = MutableStateFlow<Result<ArticleListBean>?>(null)

    private val _articleSearchState = MutableStateFlow<Result<ArticleListBean>?>(null)

    val articleState = _articleState.asStateFlow()

    val articleSearchState = _articleSearchState.asStateFlow()

    fun getWxArticleListCache(id: Int, page: Int) {
        WxRequest.getWxArticleListCache(id, page, object : RequestListener<ArticleListBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: ArticleListBean) {
                viewModelScope.launch {
                    _articleState.value = Result.success(data)
                }

            }

            override fun onFailed(code: Int, msg: String?) {}

            override fun onError(handle: ExceptionHandle?) {}

            override fun onFinish() {}
        })
    }

    fun getWxArticleList(id: Int, page: Int, refresh: Boolean) {
        WxRequest.getWxArticleList(rxLife!!, refresh, id, page,
            object : RequestListener<ArticleListBean> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: ArticleListBean) {
                    viewModelScope.launch {
                        _articleState.value = Result.success(data)
                    }
                }

                override fun onFailed(code: Int, msg: String?) {
                    viewModelScope.launch {
                        _articleState.value = Result.failure(Exception(msg))
                    }
                }

                override fun onError(handle: ExceptionHandle?) {}

                override fun onFinish() {}
            })
    }

    fun getWxArticleListSearch(id: Int, page: Int, key: String, refresh: Boolean) {
        WxRequest.getWxArticleList(rxLife!!, refresh, id, page, key,
            object : RequestListener<ArticleListBean> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: ArticleListBean) {
                    viewModelScope.launch {
                        _articleSearchState.value = Result.success(data)
                    }
                }

                override fun onFailed(code: Int, msg: String?) {
                    viewModelScope.launch {
                        _articleSearchState.value = Result.failure(Exception(msg))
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