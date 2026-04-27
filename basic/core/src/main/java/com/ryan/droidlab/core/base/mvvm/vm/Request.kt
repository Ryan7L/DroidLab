package com.ryan.droidlab.core.base.mvvm.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ==================== 模式一：纯状态模式 ====================

/**
 * 纯状态模式：结果直接写入 [UiState]，适合页面初始化加载。
 *
 * 状态流转：Idle → Loading → Success / Empty / Error
 *
 * 适用场景：
 * - 列表首次加载
 * - 详情页数据拉取
 * - 任何"结果需要持久展示在页面上"的场景
 *
 * @param state        目标状态流
 * @param showLoading  是否展示 Loading，默认 true
 * @param loadingType  Loading 样式，默认全屏 Dialog
 * @param emptyMessage 空状态提示文案
 * @param emptyChecker 自定义空判断，true → Empty，默认见 [isConsideredEmpty]
 * @param dispatcher   协程调度器，默认 IO
 * @param onSuccess    成功副作用回调（埋点等），在状态写入前执行
 * @param onError      失败副作用回调（日志等），在状态写入前执行
 * @param block        实际的挂起请求函数
 */
fun <T> ViewModel.requestAsState(
    state: MutableStateFlow<UiState<T>>,
    showLoading: Boolean = true,
    loadingType: UiState.Loading.Type = UiState.Loading.Type.DIALOG,
    emptyMessage: String? = null,
    emptyChecker: (T) -> Boolean = { it.isConsideredEmpty() },
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    onSuccess: ((T) -> Unit)? = null,
    onError: ((Throwable) -> Unit)? = null,
    block: suspend () -> T,
) {
    viewModelScope.launch {
        if (showLoading) state.emitLoading(loadingType)

        runCatching {
            withContext(dispatcher) { block() }
        }.onSuccess { data ->
            onSuccess?.invoke(data)
            if (emptyChecker(data)) state.emitEmpty(emptyMessage)
            else state.emitSuccess(data)
        }.onFailure { e ->
            onError?.invoke(e)
            state.emitError(message = e.message, cause = e)
        }
    }
}

// ==================== 模式二：状态 + 事件模式 ====================

/**
 * 状态 + 事件模式：[state] 控制 Loading 展示，结果以 [UiEvent.Result] 一次性发送。
 *
 * 状态流转：Idle → Loading → Idle（结果通过 Event 通知，不写入 State）
 *
 * 适用场景：
 * - 表单提交（成功后需要导航，不需要在当前页持久展示结果）
 * - 编辑保存（完成后关闭页面）
 * - 任何"有 Loading 遮罩，但结果是一次性的"场景
 *
 * @param state        用于控制 Loading 显示的状态流
 * @param eventChannel 结果事件通道
 * @param tag          事件标识，区分同一页面多个请求
 * @param loadingType  Loading 样式，默认全屏 Dialog
 * @param emptyMessage 空状态提示文案
 * @param emptyChecker 自定义空判断
 * @param dispatcher   协程调度器，默认 IO
 * @param onSuccess    成功副作用回调
 * @param onError      失败副作用回调
 * @param block        实际的挂起请求函数
 */
fun <T> ViewModel.requestWithLoading(
    state: MutableStateFlow<UiState<T>>,
    eventChannel: Channel<UiEvent>,
    tag: String = "",
    loadingType: UiState.Loading.Type = UiState.Loading.Type.DIALOG,
    emptyMessage: String? = null,
    emptyChecker: (T) -> Boolean = { it.isConsideredEmpty() },
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    onSuccess: ((T) -> Unit)? = null,
    onError: ((Throwable) -> Unit)? = null,
    block: suspend () -> T,
) {
    viewModelScope.launch {
        state.emitLoading(loadingType)

        runCatching {
            withContext(dispatcher) { block() }
        }.onSuccess { data ->
            onSuccess?.invoke(data)
            if (emptyChecker(data)) eventChannel.sendEmpty(emptyMessage, tag)
            else eventChannel.sendSuccess(data, tag)
        }.onFailure { e ->
            onError?.invoke(e)
            eventChannel.sendFailure(message = e.message, cause = e, tag = tag)
        }

        // 请求完成后重置为 Idle，避免旋转屏幕后重放 Loading 状态
        state.emitIdle()
    }
}

// ==================== 模式三：纯事件模式 ====================

/**
 * 纯事件模式：无 Loading 遮罩，结果以 [UiEvent.Result] 一次性发送。
 *
 * 适用场景：
 * - 后台静默操作（删除、收藏、点赞）
 * - 不需要 Loading 遮罩的轻量操作
 * - 任何"Fire and forget，只关心结果"的场景
 *
 * @param eventChannel 结果事件通道
 * @param tag          事件标识，区分同一页面多个请求
 * @param emptyMessage 空状态提示文案
 * @param emptyChecker 自定义空判断
 * @param dispatcher   协程调度器，默认 IO
 * @param onSuccess    成功副作用回调
 * @param onError      失败副作用回调
 * @param block        实际的挂起请求函数
 */
fun <T> ViewModel.requestAsEvent(
    eventChannel: Channel<UiEvent>,
    tag: String = "",
    emptyMessage: String? = null,
    emptyChecker: (T) -> Boolean = { it.isConsideredEmpty() },
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    onSuccess: ((T) -> Unit)? = null,
    onError: ((Throwable) -> Unit)? = null,
    block: suspend () -> T,
) {
    viewModelScope.launch {
        runCatching {
            withContext(dispatcher) { block() }
        }.onSuccess { data ->
            onSuccess?.invoke(data)
            if (emptyChecker(data)) eventChannel.sendEmpty(emptyMessage, tag)
            else eventChannel.sendSuccess(data, tag)
        }.onFailure { e ->
            onError?.invoke(e)
            eventChannel.sendFailure(message = e.message, cause = e, tag = tag)
        }
    }
}