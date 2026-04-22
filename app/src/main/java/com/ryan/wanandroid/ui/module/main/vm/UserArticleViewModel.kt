package com.ryan.wanandroid.ui.module.main.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.oldModel.bean.PageBean
import com.ryan.wanandroid.oldModel.model.ArticleBean
import com.ryan.wanandroid.oldModel.request.MainRequest
import com.ryan.wanandroid.widget.CollectView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class UserArticleViewModel: BaseViewModel() {

    private val _userArticleState = MutableStateFlow<Result<PageBean<ArticleBean>>?>(null)

    val userArticleState = _userArticleState.asStateFlow()


    fun getUserArticleListCache(page: Int) {
        MainRequest.getUserArticleListCache(page, object : RequestListener<PageBean<ArticleBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: PageBean<ArticleBean>) {
                viewModelScope.launch {
                    _userArticleState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String) {}

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getUserArticleList(page: Int, refresh: Boolean) {
        MainRequest.getUserArticleList(rxLife, refresh, page, object : RequestListener<PageBean<ArticleBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: PageBean<ArticleBean>) {
                viewModelScope.launch {
                    _userArticleState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _userArticleState.value = Result.failure(Exception())
                }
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