package com.ryan.wanandroid.utils.ext

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.common.base.mvvm.vm.UiState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

// ── 工厂函数 ──────────────────────────────────────────────────────────────────

/**
 * 创建用于承载 UI 状态的 StateFlow，初始值为 Idle
 */
fun <T> ViewModel.uiStateFlow() = MutableStateFlow<UiState<T>>(UiState.Idle)

/**
 * 创建用于一次性事件的 SharedFlow
 * extraBufferCapacity = 1 保证 emit 不会因无 collector 而挂起
 */
fun <T> ViewModel.eventFlow() = MutableSharedFlow<T>(
    extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST
)

// ── 请求扩展 ──────────────────────────────────────────────────────────────────

/**
 * 将挂起请求的结果写入 StateFlow
 *
 * @param showLoading 是否在请求前置为 Loading 状态
 * @param request 挂起的网络请求，返回 Result<T>
 */
fun <T> ViewModel.requestToState(
    flow: MutableStateFlow<UiState<T>>,
    showLoading: Boolean = false,
    loadingType: UiState.Loading.Type = UiState.Loading.Type.DIALOG,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    request: suspend () -> Result<T>,
) {
    viewModelScope.launch(dispatcher) {
        if (showLoading) flow.emit(UiState.Loading(loadingType))
        request().onSuccess { flow.emit(UiState.Success(it)) }
            .onFailure { flow.emit(UiState.Error(it.message)) }
    }
}

/**
 * 将挂起请求的结果写入 SharedFlow（一次性事件场景）
 *
 * @param request 挂起的网络请求，返回 Result<T>
 */
fun <T> ViewModel.requestToEvent(
    flow: MutableSharedFlow<Result<T>>,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    request: suspend () -> Result<T>,
) {
    viewModelScope.launch(dispatcher) {
        flow.emit(request())
    }
}

/**
 * 纯副作用请求，不关心 UI 状态（如埋点、静默同步）
 */
fun ViewModel.requestSilently(
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    onError: (Throwable) -> Unit = {},
    request: suspend () -> Unit,
) {
    viewModelScope.launch(dispatcher) {
        runCatching { request() }.onFailure(onError)
    }
}

fun <T> Result<Result<T>>.flatten(): Result<T> =
    fold(onSuccess = { it }, onFailure = { Result.failure(it) })