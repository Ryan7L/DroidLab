package com.ryan.wanandroid.ui.module.question.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.ArticleDto
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.http.request.MainRequest
import com.ryan.wanandroid.http.request.QuestionRequest
import com.ryan.devdroid.common.ui.widget.CollectView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class QuestionViewModel: BaseViewModel() {

    private val _questionState = MutableStateFlow<Result<PageModel<ArticleModel>>?>(null)

    val questionState = _questionState.asStateFlow()



    fun getQuestionListCache(page: Int) {
        QuestionRequest.getQuestionListCache(page, object : RequestListener<PageDto<ArticleDto>> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: PageDto<ArticleDto>) {
                viewModelScope.launch {
                    _questionState.value = Result.success(data.toModel { it.toModel() })
                }

            }

            override fun onFailed(code: Int, msg: String) {}
            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        })
    }

    fun getQuestionList(page: Int) {
        QuestionRequest.getQuestionList(rxLife!!, page, object : RequestListener<PageDto<ArticleDto>> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: PageDto<ArticleDto>) {
                viewModelScope.launch {
                    _questionState.value = Result.success(data.toModel { it.toModel() })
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

    fun collect(item: ArticleModel, v: CollectView) {
        addToRxLife(MainRequest.collectArticle(item.id, object : RequestListener<BaseBean?> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: BaseBean?) {
                item.collect = true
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

    fun uncollect(item: ArticleModel, v: CollectView) {
        addToRxLife(MainRequest.uncollectArticle(item.id, object : RequestListener<BaseBean?> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: BaseBean?) {
                item.collect = false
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