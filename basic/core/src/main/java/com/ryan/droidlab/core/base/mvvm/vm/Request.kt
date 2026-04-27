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
 * 纯状态模式：请求结果直接写入 [UiState]，页面持久展示。
 *
 * 状态流转：Idle → Loading → Success / Empty / Error
 *
 * 适用场景：
 * - 列表首次加载、下拉刷新
 * - 详情页数据拉取
 * - 任何"结果需要持续渲染在页面上"的场景
 *
 * @param state        目标状态流，结果直接写入此流
 * @param showLoading  是否展示 Loading，默认 true
 * @param loadingType  Loading 样式，默认全屏 Dialog
 * @param emptyMessage 空态提示文案
 * @param emptyChecker 自定义空判断，true → Empty；默认见 [isConsideredEmpty]
 * @param dispatcher   执行 [block] 的协程调度器，默认 IO
 * @param onSuccess    成功副作用（埋点等），在状态写入前执行，运行于主线程
 * @param onError      失败副作用（日志上报等），在状态写入前执行，运行于主线程
 * @param block        实际的挂起请求函数，运行于 [dispatcher]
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
 * 状态 + Channel 事件模式：[state] 控制 Loading，结果以 [UiEvent] 一次性发送给单消费者。
 *
 * 状态流转：Idle → Loading → Idle（Loading 自动重置；结果通过 Channel 通知，不写入 State）
 *
 * 适用场景：
 * - 表单提交（成功后导航离开，不需要在当前页持久展示结果）
 * - 编辑保存（完成后关闭页面）
 * - 任何"有 Loading 遮罩、结果一次性消费、且只有当前页面关心结果"的场景
 *
 * > Channel vs SharedFlow：此模式仅有**单一消费者**（当前页面），
 * > 旋转屏幕后不需重放事件，Channel 是最合适的选择。
 * > 若多个订阅者均需感知结果，请改用 [requestWithBroadcast]。
 *
 * @param state        用于控制 Loading 遮罩的状态流，请求结束后自动重置为 Idle
 * @param eventChannel 结果事件通道，对应 [BaseViewModel.createEventChannel]
 * @param tag          事件标识，区分同一 Channel 中多个不同请求的结果
 * @param loadingType  Loading 样式，默认全屏 Dialog
 * @param emptyMessage 空态提示文案
 * @param emptyChecker 自定义空判断
 * @param dispatcher   执行 [block] 的协程调度器，默认 IO
 * @param onSuccess    成功副作用，运行于主线程
 * @param onError      失败副作用，运行于主线程
 * @param block        实际的挂起请求函数，运行于 [dispatcher]
 */
fun <T> ViewModel.requestWithLoading(
    state: MutableStateFlow<UiState<*>>,
    eventChannel: Channel<UiEvent<T>>,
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
 * 纯 Channel 事件模式：无 Loading 遮罩，结果以 [UiEvent] 一次性发送给单消费者。
 *
 * 适用场景：
 * - 后台静默操作（点赞、收藏、删除），仅当前页面关心结果
 * - 不需要 Loading 遮罩的轻量操作
 * - 任何"Fire and forget、单消费者关心结果"的场景
 *
 * > 若多个订阅者均需感知结果，请改用 [requestAsBroadcast]。
 *
 * @param eventChannel 结果事件通道，对应 [BaseViewModel.createEventChannel]
 * @param tag          事件标识，区分同一 Channel 中多个不同请求的结果
 * @param emptyMessage 空态提示文案
 * @param emptyChecker 自定义空判断
 * @param dispatcher   执行 [block] 的协程调度器，默认 IO
 * @param onSuccess    成功副作用，运行于主线程
 * @param onError      失败副作用，运行于主线程
 * @param block        实际的挂起请求函数，运行于 [dispatcher]
 */
fun <T> ViewModel.requestAsEvent(
    eventChannel: Channel<UiEvent<T>>,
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
 * 状态 + SharedFlow 广播模式：[state] 控制 Loading，结果广播至 [broadcastFlow]（支持多消费者）。
 *
 * 状态流转：Idle → Loading → Idle（Loading 自动重置；结果通过 SharedFlow 广播）
 *
 * 适用场景：
 * - 多个 Fragment 共享同一 ViewModel，均需响应操作结果
 *   （如编辑页保存后，列表页和详情页同步刷新）
 * - 跨 Activity 的全局操作反馈（如加购后通知底部 Tab 徽标更新）
 * - 任何"有 Loading 遮罩、多消费者需同时感知结果"的场景
 *
 * > Channel vs SharedFlow：
 * > - 单消费者、事件不重放 → [requestWithLoading]（Channel）
 * > - 多消费者、或需重放最近结果（replay=1）→ 此方法（SharedFlow）
 *
 * ⚠️ [broadcastFlow] 默认 DROP_OLDEST，短时间大量结果可能丢弃旧事件，
 *    如不允许丢失请调大 [BaseViewModel.createBroadcastFlow] 的 capacity。
 *
 * @param state         用于控制 Loading 遮罩的状态流，请求结束后自动重置为 Idle
 * @param broadcastFlow 结果广播流，对应 [BaseViewModel.createBroadcastFlow]
 * @param tag           事件标识，区分同一广播流中多个不同请求的结果
 * @param loadingType   Loading 样式，默认全屏 Dialog
 * @param emptyMessage  空态提示文案
 * @param emptyChecker  自定义空判断
 * @param dispatcher    执行 [block] 的协程调度器，默认 IO
 * @param onSuccess     成功副作用，运行于主线程
 * @param onError       失败副作用，运行于主线程
 * @param block         实际的挂起请求函数，运行于 [dispatcher]
 */
fun <T> ViewModel.requestWithBroadcast(
    state: MutableStateFlow<UiState<*>>,
    broadcastFlow: MutableSharedFlow<UiEvent<T>>,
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
 * 纯 SharedFlow 广播模式：无 Loading 遮罩，结果广播至 [broadcastFlow]（支持多消费者）。
 *
 * 适用场景：
 * - 多页面均需响应的静默操作（关注/取关后，所有显示该用户的页面同步状态）
 * - 全局数据变更通知（点赞后，所有持有该内容的页面刷新角标）
 * - 跨 ViewModel 结果通知（操作完成后通知其他 ViewModel 重新拉取数据）
 * - 任何"Fire and forget、多消费者均关心结果"的场景
 *
 * > Channel vs SharedFlow：
 * > - 单消费者 → [requestAsEvent]（Channel）
 * > - 多消费者 → 此方法（SharedFlow）
 *
 * @param broadcastFlow 结果广播流，对应 [BaseViewModel.createBroadcastFlow]
 * @param tag           事件标识，区分同一广播流中多个不同请求的结果
 * @param emptyMessage  空态提示文案
 * @param emptyChecker  自定义空判断
 * @param dispatcher    执行 [block] 的协程调度器，默认 IO
 * @param onSuccess     成功副作用，运行于主线程
 * @param onError       失败副作用，运行于主线程
 * @param block         实际的挂起请求函数，运行于 [dispatcher]
 */
fun <T> ViewModel.requestAsBroadcast(
    broadcastFlow: MutableSharedFlow<UiEvent<T>>,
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