package com.ryan.wanandroid.ui.module.question.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.oldModel.bean.PageBean
import com.ryan.wanandroid.oldModel.model.ArticleBean
import com.ryan.wanandroid.oldModel.request.MainRequest
import com.ryan.wanandroid.oldModel.request.QuestionRequest
import com.ryan.wanandroid.widget.CollectView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class QuestionViewModel: BaseViewModel() {

    private val _questionState = MutableStateFlow<Result<PageBean<ArticleBean>>?>(null)

    val questionState = _questionState.asStateFlow()



    fun getQuestionListCache(page: Int) {
        QuestionRequest.getQuestionListCache(page, object : RequestListener<PageBean<ArticleBean>> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: PageBean<ArticleBean>) {
                viewModelScope.launch {
                    _questionState.value = Result.success(data)
                }

            }

            override fun onFailed(code: Int, msg: String) {}
            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        })
    }

    fun getQuestionList(page: Int) {
        QuestionRequest.getQuestionList(rxLife!!, page, object : RequestListener<PageBean<ArticleBean>> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: PageBean<ArticleBean>) {
                viewModelScope.launch {
                    _questionState.value = Result.success(data)
                }

            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _questionState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        })
    }

    fun collect(item: ArticleBean, v: CollectView) {
        addToRxLife(MainRequest.collectArticle(item.id, object : RequestListener<BaseBean?> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: BaseBean?) {
                item.isCollect = true
                if (!v.isChecked) {
                    v.toggle()
                }
                CollectionEvent.postCollectWithArticleId(item.id)
            }

            override fun onFailed(code: Int, msg: String) {
                if (v.isChecked) {
                    v.toggle()
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

    fun uncollect(item: ArticleBean, v: CollectView) {
        addToRxLife(MainRequest.uncollectArticle(item.id, object : RequestListener<BaseBean?> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: BaseBean?) {
                item.isCollect = false
                if (v.isChecked) {
                    v.toggle()
                }
                CollectionEvent.postUnCollectWithArticleId(item.id)
            }

            override fun onFailed(code: Int, msg: String) {
                if (!v.isChecked) {
                    v.toggle()
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }
}