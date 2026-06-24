package com.ryan.wanandroid.ui.module.explore.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.DailyNewsDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.DailyNewsModel
import com.ryan.wanandroid.http.request.DailyNewsRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class TrendingViewModel: BaseViewModel() {

    private val _dailyNewState = MutableStateFlow<Result<List<DailyNewsModel>>?>(null)

    val dailyNewState = _dailyNewState.asStateFlow()
    fun getDailyNewsFromCache() {
        DailyNewsRequest.getDailyNewsFromCache(object : RequestListener<List<DailyNewsDto>> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: List<DailyNewsDto>) {
                viewModelScope.launch {
                    _dailyNewState.value = Result.success(data.map { it.toModel() })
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
        DailyNewsRequest.getDailyNewsFromNet(rxLife!!, object : RequestListener<List<DailyNewsDto>> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: List<DailyNewsDto>) {
                viewModelScope.launch {
                    _dailyNewState.value = Result.success(data.map { it.toModel() })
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