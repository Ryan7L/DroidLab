package com.ryan.wanandroid.ui.module.knowledge.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestCallback
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.oldModel.bean.PageBean
import com.ryan.wanandroid.oldModel.request.KnowledgeRequest
import com.ryan.wanandroid.oldModel.model.ArticleBean
import com.ryan.wanandroid.oldModel.request.MainRequest
import com.ryan.wanandroid.widget.CollectView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class KnowledgeTopicViewModel: BaseViewModel() {

    private val _knowledgeArticleState = MutableStateFlow<Result<PageBean<ArticleBean>>?>(null)

    val knowledgeArticleState = _knowledgeArticleState.asStateFlow()

    fun getKnowledgeArticleListCache(id: Int, page: Int) {
        KnowledgeRequest.getKnowledgeArticleListCache(id, page, object : RequestCallback<PageBean<ArticleBean>>() {
            override fun onSuccess(code: Int, data: PageBean<ArticleBean>) {
                viewModelScope.launch {
                    _knowledgeArticleState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String) {}
        })
    }

    fun getKnowledgeArticleList(id: Int, page: Int, refresh: Boolean) {
        KnowledgeRequest.getKnowledgeArticleList(rxLife, refresh, id, page, object : RequestCallback<PageBean<ArticleBean>>() {
            override fun onSuccess(code: Int, data: PageBean<ArticleBean>) {
                viewModelScope.launch {
                    _knowledgeArticleState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _knowledgeArticleState.value = Result.failure(Exception(msg))
                }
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