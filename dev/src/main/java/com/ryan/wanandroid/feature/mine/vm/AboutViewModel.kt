package com.ryan.wanandroid.feature.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.dev.data.mapper.toModel
import com.ryan.dev.data.repository.DevRepo
import com.ryan.dev.domain.model.AppVersionModel
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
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
        
        viewModelScope.launch {
            DevRepo.getAppVersion().map { it.toModel() }.onSuccess {
                _batesVersionEvent.emit(
                    AppVersionResult(
                        updateType = updateType,
                        result = Result.success(it)
                    )
                )
            }.onFailure {
                _batesVersionEvent.emit(
                    AppVersionResult(
                        updateType = updateType,
                        result = Result.failure(it)
                    )
                )
            }
        }
    }

    /**
     * Beta 更新
     */
    fun betaUpdate(updateType: Int) {
        viewModelScope.launch {
            DevRepo.getAppVersion().map { it.toModel() }.onSuccess {
                _batesVersionEvent.emit(
                    AppVersionResult(
                        updateType = updateType,
                        result = Result.success(it)
                    )
                )
            }.onFailure {
                _batesVersionEvent.emit(
                    AppVersionResult(
                        updateType = updateType,
                        result = Result.failure(it)
                    )
                )
            }
        }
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