package com.ryan.wanandroid.module.navigation.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.navigation.model.NaviBean
import com.ryan.wanandroid.module.navigation.model.NaviRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class NaviViewModel : BaseViewModel() {
    private val _naviState = MutableStateFlow<Result<List<NaviBean>>?>(null)
    val naviState = _naviState.asStateFlow()

    fun getKnowledgeListCache() {
        NaviRequest.getNaviListCache(object : RequestListener<List<NaviBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<NaviBean>) {
                viewModelScope.launch {
                    _naviState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String) {}

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getKnowledgeList() {
        NaviRequest.getNaviList(rxLife!!, object : RequestListener<List<NaviBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<NaviBean>) {
                viewModelScope.launch {
                    _naviState.value = Result.success(data)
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