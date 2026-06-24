package com.ryan.wanandroid.common.base.mvvm.vm

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * [BaseViewModel] 请求扩展，提供五种模式统一封装协程请求的生命周期、Loading、结果分发。
 *
 * 所有模式均在 [BaseViewModel] 上扩展（而非 [androidx.lifecycle.ViewModel]），
 * 以便在 [Throwable] 处理阶段统一调用 [BaseViewModel.handleException] 拦截 [NeedLoginException]。
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 模式速查
 * ─────────────────────────────────────────────────────────────────────
 *
 * | 函数                 | Loading | 结果载体   | 消费者 |
 * |----------------------|---------|------------|--------|
 * | requestAsState       | ✅      | UiState    | 单页面 |
 * | requestWithLoading   | ✅      | Channel    | 单页面 |
 * | requestAsEvent       | ❌      | Channel    | 单页面 |
 * | requestWithBroadcast | ✅      | SharedFlow | 多页面 |
 * | requestAsBroadcast   | ❌      | SharedFlow | 多页面 |
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ NeedLoginException 拦截
 * ─────────────────────────────────────────────────────────────────────
 *
 * 所有模式在 onFailure 分支中优先调用 [BaseViewModel.handleException]：
 * - 返回 true（NeedLoginException）→ 终止错误流程，不写入 Error 状态 / Failure 事件
 * - 返回 false（其他异常）→ 正常写入错误状态，UI 侧 onError 接收
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ transformer 参数
 * ─────────────────────────────────────────────────────────────────────
 *
 * 用于在发送前将"非 null 但逻辑为空"的数据转为 null，触发 UI 侧 onEmpty：
 * ```kotlin
 * requestAsState(
 *     state       = _listState,
 *     transformer = { it.takeIf(List<*>::isNotEmpty) },
 * ) {
 *     repository.getArticleList()
 * }
 * ```
 */

// ==================== 模式一：纯状态模式 ====================

/**
 * 纯状态模式：请求结果直接写入 [UiState]，页面持久展示。
 *
 * 状态流转：Idle → Loading → Success(data / null) / Error
 *
 * 适用场景：列表加载、详情页拉取，任何"结果需要持续渲染"的场景。
 *
 * @param state       目标状态流
 * @param showLoading 是否展示 Loading，默认 true
 * @param loadingType Loading 样式，默认全屏 Dialog
 * @param transformer 成功数据转换，返回 null 则 UI 侧触发 onEmpty；默认透传
 * @param dispatcher  执行 [block] 的调度器，默认 IO
 * @param onSuccess   成功副作用（埋点等），运行于主线程
 * @param onError     失败副作用（日志上报等），运行于主线程
 * @param block       实际的挂起请求，运行于 [dispatcher]
 */
fun <T> BaseViewModel.requestAsState(
    state: MutableStateFlow<UiState<T>>,
    showLoading: Boolean = true,
    loadingType: UiState.Loading.Type = UiState.Loading.Type.DIALOG,
    transformer: (T) -> T? = { it },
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
            state.emitSuccess(transformer(data))
        }.onFailure { e ->
            if (handleException(e)) return@launch
            onError?.invoke(e)
            state.emitError(message = e.message, cause = e)
        }
    }
}

// ==================== 模式二：状态 + Channel 事件模式 ====================

/**
 * 状态 + Channel 事件模式：[state] 控制 Loading，结果以 [UiEvent] 一次性发送给单消费者。
 *
 * 状态流转：Idle → Loading → Idle（结果通过 Channel 通知，不写入 State）
 *
 * 适用场景：表单提交、编辑保存等"有 Loading、结果一次性消费、单消费者"的场景。
 *
 * @param state        控制 Loading 的状态流，请求结束后自动重置为 Idle
 * @param eventChannel 结果事件通道
 * @param tag          事件标识，区分同一 Channel 中多个请求的结果
 * @param loadingType  Loading 样式，默认全屏 Dialog
 * @param transformer  成功数据转换，返回 null 则 UI 侧触发 onEmpty；默认透传
 * @param dispatcher   执行 [block] 的调度器，默认 IO
 * @param onSuccess    成功副作用，运行于主线程
 * @param onError      失败副作用，运行于主线程
 * @param block        实际的挂起请求，运行于 [dispatcher]
 */
fun <T> BaseViewModel.requestWithLoading(
    state: MutableStateFlow<UiState<*>>,
    eventChannel: Channel<UiEvent<T>>,
    tag: String = "",
    loadingType: UiState.Loading.Type = UiState.Loading.Type.DIALOG,
    transformer: (T) -> T? = { it },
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
            eventChannel.sendSuccess(transformer(data), tag)
        }.onFailure { e ->
            if (handleException(e)) return@launch
            onError?.invoke(e)
            eventChannel.sendFailure(message = e.message, cause = e, tag = tag)
        }
        
        state.emitIdle()
    }
}

// ==================== 模式三：纯 Channel 事件模式 ====================

/**
 * 纯 Channel 事件模式：无 Loading，结果以 [UiEvent] 一次性发送给单消费者。
 *
 * 适用场景：点赞、收藏、删除等"静默操作、单消费者"的场景。
 *
 * @param eventChannel 结果事件通道
 * @param tag          事件标识
 * @param transformer  成功数据转换，返回 null 则 UI 侧触发 onEmpty；默认透传
 * @param dispatcher   执行 [block] 的调度器，默认 IO
 * @param onSuccess    成功副作用，运行于主线程
 * @param onError      失败副作用，运行于主线程
 * @param block        实际的挂起请求，运行于 [dispatcher]
 */
fun <T> BaseViewModel.requestAsEvent(
    eventChannel: Channel<UiEvent<T>>,
    tag: String = "",
    transformer: (T) -> T? = { it },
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
            eventChannel.sendSuccess(transformer(data), tag)
        }.onFailure { e ->
            if (handleException(e)) return@launch
            onError?.invoke(e)
            eventChannel.sendFailure(message = e.message, cause = e, tag = tag)
        }
    }
}

// ==================== 模式四：状态 + SharedFlow 广播模式 ====================

/**
 * 状态 + SharedFlow 广播模式：[state] 控制 Loading，结果广播至 [broadcastFlow]（多消费者）。
 *
 * 状态流转：Idle → Loading → Idle（结果通过 SharedFlow 广播）
 *
 * 适用场景：多 Fragment 共享 ViewModel、跨 Activity 全局反馈等"多消费者"场景。
 *
 * @param state         控制 Loading 的状态流，请求结束后自动重置为 Idle
 * @param broadcastFlow 结果广播流
 * @param tag           事件标识
 * @param loadingType   Loading 样式，默认全屏 Dialog
 * @param transformer   成功数据转换，返回 null 则 UI 侧触发 onEmpty；默认透传
 * @param dispatcher    执行 [block] 的调度器，默认 IO
 * @param onSuccess     成功副作用，运行于主线程
 * @param onError       失败副作用，运行于主线程
 * @param block         实际的挂起请求，运行于 [dispatcher]
 */
fun <T> BaseViewModel.requestWithBroadcast(
    state: MutableStateFlow<UiState<*>>,
    broadcastFlow: MutableSharedFlow<UiEvent<T>>,
    tag: String = "",
    loadingType: UiState.Loading.Type = UiState.Loading.Type.DIALOG,
    transformer: (T) -> T? = { it },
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
            broadcastFlow.broadcastSuccess(transformer(data), tag)
        }.onFailure { e ->
            if (handleException(e)) return@launch
            onError?.invoke(e)
            broadcastFlow.broadcastFailure(message = e.message, cause = e, tag = tag)
        }
        
        state.emitIdle()
    }
}

// ==================== 模式五：纯 SharedFlow 广播模式 ====================

/**
 * 纯 SharedFlow 广播模式：无 Loading，结果广播至 [broadcastFlow]（多消费者）。
 *
 * 适用场景：关注/取关、全局数据变更通知等"静默操作、多消费者"的场景。
 *
 * @param broadcastFlow 结果广播流
 * @param tag           事件标识
 * @param transformer   成功数据转换，返回 null 则 UI 侧触发 onEmpty；默认透传
 * @param dispatcher    执行 [block] 的调度器，默认 IO
 * @param onSuccess     成功副作用，运行于主线程
 * @param onError       失败副作用，运行于主线程
 * @param block         实际的挂起请求，运行于 [dispatcher]
 */
fun <T> BaseViewModel.requestAsBroadcast(
    broadcastFlow: MutableSharedFlow<UiEvent<T>>,
    tag: String = "",
    transformer: (T) -> T? = { it },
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
            broadcastFlow.broadcastSuccess(transformer(data), tag)
        }.onFailure { e ->
            if (handleException(e)) return@launch
            onError?.invoke(e)
            broadcastFlow.broadcastFailure(message = e.message, cause = e, tag = tag)
        }
    }
}