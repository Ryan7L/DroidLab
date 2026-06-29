package com.ryan.wanandroid.module.knowledge.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.knowledge.model.KnowledgeRequest
import com.ryan.wanandroid.module.main.model.ChapterBean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class KnowledgeViewModel: BaseViewModel() {

    private val _knowledgeState = MutableStateFlow<Result<List<ChapterBean>>?>(null)
    val knowledgeState = _knowledgeState.asStateFlow()

    fun getKnowledgeListCache() {
        KnowledgeRequest.getKnowledgeListCache(object : RequestListener<List<ChapterBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<ChapterBean>) {
                viewModelScope.launch {
                    _knowledgeState.value = Result.success(data)
                }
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
                viewModelScope.launch {
                    _knowledgeState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _knowledgeState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getKnowledgeListCacheAndNet() {
        KnowledgeRequest.getKnowledgeListCacheAndNet(rxLife, object : RequestListener<List<ChapterBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<ChapterBean>) {
                viewModelScope.launch {
                    _knowledgeState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _knowledgeState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }
}