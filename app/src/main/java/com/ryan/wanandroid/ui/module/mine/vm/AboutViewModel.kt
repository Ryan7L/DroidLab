package com.ryan.wanandroid.ui.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.base.mvvm.vm.UiState
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.AppUpdateDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.AppUpdateModel
import com.ryan.wanandroid.http.request.MainRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class AboutViewModel : BaseViewModel() {

    // App 更新
    private val _appVersionEvent = MutableSharedFlow<Result<AppVersionResult>>()//createEvent<UiState<AppVersionResult>>()
    val appVersionEvent = _appVersionEvent.asSharedFlow()

    // Beta 更新
    private val _batesVersionEvent = MutableSharedFlow<Result<AppVersionResult>>()//createEvent<UiState<AppVersionResult>>()
    val batesVersionEvent = _batesVersionEvent.asSharedFlow()

    /**
     * 正式版本更新
     */
    fun update(updateType: Int) {
        MainRequest.update(rxLife, object : RequestListener<AppUpdateDto> {

            override fun onStart() {
//                showLoadingBar()
//                viewModelScope.launch {
//                    _appVersionEvent.emit(
//                        UiState.Loading(UiState.Loading.Type.BAR))
//                }
            }

            override fun onSuccess(code: Int, data: AppUpdateDto) {
                viewModelScope.launch {
//                    _appVersionEvent.emit(
//                        UiState.Success(
//                        AppVersionResult(
//                            updateType = updateType,
//                            result = Result.success(data.toModel())
//                        )
//                    ))
                    _appVersionEvent.emit(Result.success(AppVersionResult(
                        updateType = updateType,
                        result = Result.success(data.toModel())
                    )))
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
//                    _appVersionEvent.emit(
//                        UiState.Success(
//                            AppVersionResult(
//                                updateType = updateType,
//                                result = Result.failure(Exception(msg))
//                            )
//                        ))
                    _appVersionEvent.emit(
                        Result.success(
                            AppVersionResult(
                                updateType = updateType,
                                result = Result.failure(Exception(msg))
                            )
                        ))

                }
            }

            override fun onError(handle: ExceptionHandle) {
                viewModelScope.launch {
//                    _appVersionEvent.emit(
//                        UiState.Success(
//                            AppVersionResult(
//                                updateType = updateType,
//                                result = Result.failure( Exception("Unknown Error"))
//                            )
//                        ))
                    _appVersionEvent.emit(
                        Result.success(
                            AppVersionResult(
                                updateType = updateType,
                                result = Result.failure( Exception("Unknown Error"))
                            )
                        ))
                }
            }

            override fun onFinish() {
//                dismissLoadingBar()
            }
        })
    }

    /**
     * Beta 更新
     */
    fun betaUpdate(updateType: Int) {
        MainRequest.betaUpdate(rxLife, object : RequestListener<AppUpdateDto> {

            override fun onStart() {
//                viewModelScope.launch {
//                    _appVersionEvent.emit(
//                        UiState.Loading(UiState.Loading.Type.BAR))
//                }
            }

            override fun onSuccess(code: Int, data: AppUpdateDto) {
                viewModelScope.launch {
//                    _batesVersionEvent.emit(
//                        UiState.Success(
//                            AppVersionResult(
//                                updateType = updateType,
//                                result = Result.success(data.toModel())
//                            )
//                        )
//                    )
                    _batesVersionEvent.emit(
                        Result.success(
                            AppVersionResult(
                                updateType = updateType,
                                result = Result.success(data.toModel())
                            )
                        )
                    )
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
//                    _batesVersionEvent.emit(
//                        UiState.Success(
//                            AppVersionResult(
//                                updateType = updateType,
//                                result = Result.failure(Exception(msg))
//                            )
//                        )
//                    )
                }
            }

            override fun onError(handle: ExceptionHandle) {
                viewModelScope.launch {
//                    _batesVersionEvent.emit(
//                        UiState.Success(
//                            AppVersionResult(
//                                updateType = updateType,
//                                result = Result.failure(Exception("Unknown Error"))
//                            )
//                        )
//                    )
                }
            }

            override fun onFinish() {
//                dismissLoadingBar()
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
    val result: Result<AppUpdateModel>
)