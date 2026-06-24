package com.ryan.wanandroid.ui.module.navigation.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.ResourceNavDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.ResourceNavModel
import com.ryan.wanandroid.http.request.NaviRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class ResourceViewModel : BaseViewModel() {
    private val _naviState = MutableStateFlow<Result<List<ResourceNavModel>>?>(null)
    val naviState = _naviState.asStateFlow()
    
    fun getKnowledgeListCache() {
        NaviRequest.getNaviListCache(object : RequestListener<List<ResourceNavDto>> {
            override fun onStart() {}
            
            override fun onSuccess(code: Int, data: List<ResourceNavDto>) {
                viewModelScope.launch {
                    _naviState.value = Result.success(data.map { it.toModel() })
                }
            }
            
            override fun onFailed(code: Int, msg: String) {}
            
            override fun onError(handle: ExceptionHandle) {}
            
            override fun onFinish() {}
        })
    }
    
    fun getKnowledgeList() {
        NaviRequest.getNaviList(rxLife!!, object : RequestListener<List<ResourceNavDto>> {
            override fun onStart() {}
            
            override fun onSuccess(code: Int, data: List<ResourceNavDto>) {
                viewModelScope.launch {
                    _naviState.value = Result.success(data.map { it.toModel() })
                }
            }
            
            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _naviState.value = Result.failure(Exception(msg))
                }
            }
            
            
            override fun onError(handle: ExceptionHandle) {}
            
            override fun onFinish() {}
        })
    }
}