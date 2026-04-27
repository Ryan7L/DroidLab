package com.ryan.droidlab.core.base.mvvm.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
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

// ==================== 模式二：状态 + Channel 事件模式 ====================

/**
 * 状态 + Channel 事件模式：[state] 控制 Loading 展示，结果以 [UiEvent.Result] 一次性发送到 [eventChannel]。
 *
 * 状态流转：Idle → Loading → Idle（结果通过 Channel 事件通知，不写入 State）
 *
 * 适用场景：
 * - 表单提交（成功后需要导航，不需要在当前页持久展示结果）
 * - 编辑保存（完成后关闭页面）
 * - 任何"有 Loading 遮罩，但结果是一次性的，且只有单一消费者"的场景
 *
 * > Channel vs SharedFlow 选择：此模式仅有**单一订阅者**（当前页面）消费结果，
 * > 旋转屏幕后不需重放事件，使用 Channel 是最合适的选择。
 * > 若多个订阅者需要同时感知结果，请改用 [requestWithBroadcast]。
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

// ==================== 模式三：纯 Channel 事件模式 ====================

/**
 * 纯 Channel 事件模式：无 Loading 遮罩，结果以 [UiEvent.Result] 一次性发送到 [eventChannel]。
 *
 * 适用场景：
 * - 后台静默操作（删除、收藏、点赞），仅当前页面关心结果
 * - 不需要 Loading 遮罩的轻量操作
 * - 任何"Fire and forget，只有单一消费者关心结果"的场景
 *
 * > 若多个页面（订阅者）均需感知操作结果，请改用 [requestAsBroadcast]。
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

// ==================== 模式四：状态 + SharedFlow 广播模式 ====================

/**
 * 状态 + SharedFlow 广播模式：[state] 控制 Loading 展示，结果广播至 [broadcastFlow]（支持多订阅者）。
 *
 * 状态流转：Idle → Loading → Idle（Loading 结束后自动重置，结果通过 SharedFlow 广播）
 *
 * 适用场景：
 * - 多个 Fragment 共享同一 ViewModel，均需响应操作结果（如编辑页保存后通知列表页 + 详情页同步刷新）
 * - 跨 Activity 的全局操作反馈（如购物车加购后通知底部 Tab 徽标更新）
 * - 任何"有 Loading 遮罩，且多个订阅者需要同时感知结果"的场景
 *
 * > Channel vs SharedFlow 选择：
 * > - 单一消费者、事件不可重放 → [requestWithLoading]（Channel）
 * > - 多消费者、或屏幕旋转后需重放最近一次结果（replay=1）→ 此方法（SharedFlow）
 *
 * ⚠️ 注意：[broadcastFlow] 的 `onBufferOverflow` 策略为 `DROP_OLDEST`，
 * 短时间内大量结果可能丢弃旧事件，如不允许丢失请调大 [createBroadcastFlow] 的 capacity。
 *
 * @param state         用于控制 Loading 显示的状态流
 * @param broadcastFlow 结果广播流（通常由 [BaseViewModel.createBroadcastFlow] 创建）
 * @param tag           事件标识，区分同一 ViewModel 多个请求
 * @param loadingType   Loading 样式，默认全屏 Dialog
 * @param emptyMessage  空状态提示文案
 * @param emptyChecker  自定义空判断
 * @param dispatcher    协程调度器，默认 IO
 * @param onSuccess     成功副作用回调
 * @param onError       失败副作用回调
 * @param block         实际的挂起请求函数
 */
fun <T> ViewModel.requestWithBroadcast(
    state: MutableStateFlow<UiState<*>>,
    broadcastFlow: MutableSharedFlow<UiEvent>,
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
            if (emptyChecker(data)) broadcastFlow.broadcastEmpty(emptyMessage, tag)
            else broadcastFlow.broadcastSuccess(data, tag)
        }.onFailure { e ->
            onError?.invoke(e)
            broadcastFlow.broadcastFailure(message = e.message, cause = e, tag = tag)
        }
        
        // 请求完成后重置为 Idle，避免旋转屏幕后重放 Loading 状态
        state.emitIdle()
    }
}

// ==================== 模式五：纯 SharedFlow 广播模式 ====================

/**
 * 纯 SharedFlow 广播模式：无 Loading 遮罩，结果广播至 [broadcastFlow]（支持多订阅者）。
 *
 * 适用场景：
 * - 多页面均需响应的静默操作（如关注/取关后通知所有显示该用户的页面同步状态）
 * - 全局数据变更通知（点赞、收藏后通知所有持有该内容的页面刷新角标）
 * - 跨 ViewModel 结果通知（A 操作完成后通知 B ViewModel 重新拉取数据）
 * - 任何"Fire and forget，多个观察者均关心结果"的场景
 *
 * > Channel vs SharedFlow 选择：
 * > - 单一消费者 → [requestAsEvent]（Channel）
 * > - 多消费者 → 此方法（SharedFlow）
 *
 * @param broadcastFlow 结果广播流（通常由 [BaseViewModel.createBroadcastFlow] 创建）
 * @param tag           事件标识，区分同一 ViewModel 多个请求
 * @param emptyMessage  空状态提示文案
 * @param emptyChecker  自定义空判断
 * @param dispatcher    协程调度器，默认 IO
 * @param onSuccess     成功副作用回调
 * @param onError       失败副作用回调
 * @param block         实际的挂起请求函数
 */
fun <T> ViewModel.requestAsBroadcast(
    broadcastFlow: MutableSharedFlow<UiEvent>,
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
            if (emptyChecker(data)) broadcastFlow.broadcastEmpty(emptyMessage, tag)
            else broadcastFlow.broadcastSuccess(data, tag)
        }.onFailure { e ->
            onError?.invoke(e)
            broadcastFlow.broadcastFailure(message = e.message, cause = e, tag = tag)
        }
    }
}
