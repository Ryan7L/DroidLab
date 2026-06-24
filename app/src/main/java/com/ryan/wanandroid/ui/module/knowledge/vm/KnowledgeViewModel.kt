package com.ryan.wanandroid.ui.module.knowledge.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.ChapterDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.ChapterModel
import com.ryan.wanandroid.http.request.KnowledgeRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class KnowledgeViewModel: BaseViewModel() {

    private val _knowledgeState = MutableStateFlow<Result<List<ChapterModel>>?>(null)
    val knowledgeState = _knowledgeState.asStateFlow()

    fun getKnowledgeListCache() {
        KnowledgeRequest.getKnowledgeListCache(object : RequestListener<List<ChapterDto>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<ChapterDto>) {
                viewModelScope.launch {
                    _knowledgeState.value = Result.success(data.map { it.toModel() })
                }
            }

            override fun onFailed(code: Int, msg: String) {}

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getKnowledgeList() {
        KnowledgeRequest.getKnowledgeList(rxLife, object : RequestListener<List<ChapterDto>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<ChapterDto>) {
                viewModelScope.launch {
                    _knowledgeState.value = Result.success(data.map { it.toModel() })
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
        KnowledgeRequest.getKnowledgeListCacheAndNet(rxLife, object : RequestListener<List<ChapterDto>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<ChapterDto>) {
                viewModelScope.launch {
                    _knowledgeState.value = Result.success(data.map { it.toModel() })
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