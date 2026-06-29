package com.ryan.wanandroid.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.main.model.UpdateBean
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
        MainRequest.update(rxLife, object : RequestListener<UpdateBean> {

            override fun onStart() {
                showLoadingBar()
            }

            override fun onSuccess(code: Int, data: UpdateBean) {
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
        MainRequest.betaUpdate(rxLife, object : RequestListener<UpdateBean> {

            override fun onStart() {
                showLoadingBar()
            }

            override fun onSuccess(code: Int, data: UpdateBean) {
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
    val result: Result<UpdateBean>
)