package com.ryan.wanandroid.feature.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.domain.model.AppVersionModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.MainRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class AboutViewModel : BaseViewModel() {

    // App 更新
    private val _appVersionEvent = MutableSharedFlow<AppVersionResult>()
    val appVersionEvent = _appVersionEvent.asSharedFlow()

    // Beta 更新
    private val _batesVersionEvent = MutableSharedFlow<AppVersionResult>()
    val batesVersionEvent = _batesVersionEvent.asSharedFlow()

    /**
     * 正式版本更新
     */
    fun update(updateType: Int) {
        MainRequest.update(rxLife, object : RequestListener<AppVersionModel> {

            override fun onStart() {
                showLoadingBar()
            }

            override fun onSuccess(code: Int, data: AppVersionModel) {
                viewModelScope.launch {
                    _appVersionEvent.emit(
                        AppVersionResult(
                            updateType = updateType,
                            result = Result.success(data)
                        )
                    )
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _appVersionEvent.emit(
                        AppVersionResult(
                            updateType = updateType,
                            result = Result.failure(Exception(msg))
                        )
                    )
                }
            }

            override fun onError(handle: ExceptionHandle) {
                viewModelScope.launch {
                    _appVersionEvent.emit(
                        AppVersionResult(
                            updateType = updateType,
                            result = Result.failure( Exception("Unknown Error"))
                        )
                    )
                }
            }

            override fun onFinish() {
                dismissLoadingBar()
            }
        })
    }

    /**
     * Beta 更新
     */
    fun betaUpdate(updateType: Int) {
        MainRequest.betaUpdate(rxLife, object : RequestListener<AppVersionModel> {

            override fun onStart() {
                showLoadingBar()
            }

            override fun onSuccess(code: Int, data: AppVersionModel) {
                viewModelScope.launch {
                    _batesVersionEvent.emit(
                        AppVersionResult(
                            updateType = updateType,
                            result = Result.success(data)
                        )
                    )
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _batesVersionEvent.emit(
                        AppVersionResult(
                            updateType = updateType,
                            result = Result.failure(Exception(msg))
                        )
                    )
                }
            }

            override fun onError(handle: ExceptionHandle) {
                viewModelScope.launch {
                    _batesVersionEvent.emit(
                        AppVersionResult(
                            updateType = updateType,
                            result = Result.failure(Exception("Unknown Error"))
                        )
                    )
                }
            }

            override fun onFinish() {
                dismissLoadingBar()
            }
        })
    }
}

/**
 * 统一事件结构
 * 不管成功还是失败，都带 updateType
 */
data class AppVersionResult(
    val updateType: Int,
    val result: Result<AppVersionModel>
)