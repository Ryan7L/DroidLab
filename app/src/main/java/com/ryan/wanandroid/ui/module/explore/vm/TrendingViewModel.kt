package com.ryan.wanandroid.ui.module.explore.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.oldModel.model.DailyNewsBean
import com.ryan.wanandroid.oldModel.request.DailyNewsRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class TrendingViewModel: BaseViewModel() {

    private val _dailyNewState = MutableStateFlow<Result<List<DailyNewsBean>>?>(null)

    val dailyNewState = _dailyNewState.asStateFlow()
    fun getDailyNewsFromCache() {
        DailyNewsRequest.getDailyNewsFromCache(object : RequestListener<List<DailyNewsBean>> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: List<DailyNewsBean>) {
                viewModelScope.launch {
                    _dailyNewState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String?) {
                viewModelScope.launch {
                    _dailyNewState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle?) {
            }

            override fun onFinish() {
            }
        })
    }

    fun getDailyNewsFromNet() {
        DailyNewsRequest.getDailyNewsFromNet(rxLife!!, object : RequestListener<List<DailyNewsBean>> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: List<DailyNewsBean>) {
                viewModelScope.launch {
                    _dailyNewState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String?) {
                viewModelScope.launch {
                    _dailyNewState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle?) {
            }

            override fun onFinish() {
            }
        })
    }
}