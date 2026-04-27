package com.ryan.droidlab.core.base.mvvm.vm

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * UI 事件封装类，用于 ViewModel → UI 的一次性通信。
 *
 * 与 [UiState] 的区别：
 * - [UiState]  描述"页面当前是什么状态"，有持久值，可重放
 * - [UiEvent]  描述"发生了什么事"，消费一次即失效
 *
 * 典型用途：
 * - 导航跳转
 * - Toast / Snackbar 提示
 * - 弹窗展示
 * - 权限请求触发
 */
sealed class UiEvent {

    /**
     * 导航事件。
     *
     * @param route      目标路由或 Action ID（兼容 NavController / DeepLink）
     * @param args       可选的参数 Bundle，使用 [Map] 避免引入 Android 依赖
     * @param popBackTo  导航前需要弹出到的路由，null 表示不弹出
     * @param inclusive  [popBackTo] 对应的页面是否也一并弹出
     */
    data class Navigate(
        val route: String,
        val args: Map<String, Any?> = emptyMap(),
        val popBackTo: String? = null,
        val inclusive: Boolean = false,
    ) : UiEvent()

    /**
     * 返回上一页事件。
     *
     * @param result 可选的返回结果，供上一页处理
     */
    data class NavigateBack(
        val result: Map<String, Any?> = emptyMap()
    ) : UiEvent()

    /**
     * Toast 提示事件。
     *
     * @param message  提示文案
     * @param duration 显示时长，参考 [android.widget.Toast.LENGTH_SHORT]
     */
    data class Toast(
        val message: String,
        val duration: Int = android.widget.Toast.LENGTH_SHORT,
    ) : UiEvent()

    /**
     * Snackbar 提示事件。
     *
     * @param message    提示文案
     * @param actionText 操作按钮文案，null 表示无操作按钮
     * @param actionTag  操作按钮标识，由 UI 层根据 tag 决定行为
     */
    data class Snackbar(
        val message: String,
        val actionText: String? = null,
        val actionTag: String? = null,
    ) : UiEvent()

    /**
     * 对话框事件。
     *
     * @param tag  对话框唯一标识，UI 层根据 tag 决定展示哪种弹窗
     * @param args 可选参数
     */
    data class Dialog(
        val tag: String,
        val args: Map<String, Any?> = emptyMap(),
    ) : UiEvent()

    /**
     * 自定义事件，用于业务层扩展。
     *
     * 当上述预定义类型不满足需求时，可通过 [tag] + [data] 传递任意事件。
     *
     * 注意：尽量优先使用预定义子类，Custom 应作为兜底手段。
     */
    data class Custom(
        val tag: String,
        val data: Any? = null,
    ) : UiEvent()
    
    sealed class Result<out T> : UiEvent() {
        
        data class Success<T>(
            val data: T,
            val tag: String = "",
        ) : Result<T>()
        
        data class Empty(
            val message: String? = null,
            val tag: String = "",
        ) : Result<Nothing>()
        
        data class Failure(
            val message: String? = null,
            val code: Int? = null,
            val tag: String = "",
            @Transient val cause: Throwable? = null,
        ) : Result<Nothing>()
    }
}


// ==================== UiEvent.Result 链式扩展 ====================

/**
 * 当结果为 [UiEvent.Result.Success] 时执行 [block]，支持链式调用。
 *
 * 用法：
 * ```
 * event.onSuccess { data -> showList(data) }
 *      .onEmpty   { msg  -> showEmpty(msg) }
 *      .onFailure { err  -> showError(err.message) }
 * ```
 */
fun <T> UiEvent.Result<T>.onSuccess(block: (UiEvent.Result.Success<T>) -> Unit): UiEvent.Result<T> {
    if (this is UiEvent.Result.Success) block(this)
    return this
}

/**
 * 当结果为 [UiEvent.Result.Empty] 时执行 [block]，支持链式调用。
 */
fun <T> UiEvent.Result<T>.onEmpty(block: (UiEvent.Result.Empty) -> Unit): UiEvent.Result<T> {
    if (this is UiEvent.Result.Empty) block(this)
    return this
}

/**
 * 当结果为 [UiEvent.Result.Failure] 时执行 [block]，支持链式调用。
 */
fun <T> UiEvent.Result<T>.onFailure(block: (UiEvent.Result.Failure) -> Unit): UiEvent.Result<T> {
    if (this is UiEvent.Result.Failure) block(this)
    return this
}

/** 当前是否为成功结果 */
val <T> UiEvent.Result<T>.isSuccess: Boolean get() = this is UiEvent.Result.Success

/** 当前是否为空结果 */
val <T> UiEvent.Result<T>.isEmpty: Boolean get() = this is UiEvent.Result.Empty

/** 当前是否为失败结果 */
val <T> UiEvent.Result<T>.isFailure: Boolean get() = this is UiEvent.Result.Failure

/**
 * 安全获取成功数据，非 [UiEvent.Result.Success] 时返回 null。
 */
fun <T> UiEvent.Result<T>.dataOrNull(): T? = (this as? UiEvent.Result.Success)?.data

/**
 * 用于 when 表达式的穷举辅助属性，确保所有分支都被处理。
 *
 * 用法：
 * ```
 * when (event.exhaustive) {
 *     is UiEvent.Result.Success -> ...
 *     is UiEvent.Result.Empty   -> ...
 *     is UiEvent.Result.Failure -> ...
 * }
 * ```
 */
val <T> UiEvent.Result<T>.exhaustive get() = this

// ==================== Channel 发送扩展 ====================

/**
 * 发送 [UiEvent.Result.Success] 事件。
 *
 * @param data 成功数据
 * @param tag  操作来源标识，用于区分同一页面多个操作
 */
suspend fun <T> Channel<UiEvent>.sendSuccess(data: T, tag: String = "") {
    send(UiEvent.Result.Success(data = data, tag = tag))
}

/**
 * 发送 [UiEvent.Result.Empty] 事件。
 *
 * @param message 空状态提示文案
 * @param tag     操作来源标识
 */
suspend fun Channel<UiEvent>.sendEmpty(message: String? = null, tag: String = "") {
    send(UiEvent.Result.Empty(message = message, tag = tag))
}

/**
 * 发送 [UiEvent.Result.Failure] 事件。
 *
 * @param message 错误描述
 * @param code    错误码
 * @param cause   原始异常
 * @param tag     操作来源标识
 */
suspend fun Channel<UiEvent>.sendFailure(
    message: String? = null,
    code: Int? = null,
    cause: Throwable? = null,
    tag: String = "",
) {
    send(UiEvent.Result.Failure(message = message, code = code, cause = cause, tag = tag))
}

/**
 * 根据 [Result] 自动分发为对应的 [UiEvent.Result]。
 *
 * 用法：
 * ```
 * runCatching { repository.submit(form) }
 *     .sendTo(_eventChannel, tag = "submit") { it.isEmpty() }
 * ```
 *
 * @param channel      目标 Channel
 * @param tag          操作来源标识
 * @param emptyChecker 自定义空判断，返回 true 则发送 Empty，否则发送 Success
 */
suspend fun <T> Result<T>.sendTo(
    channel: Channel<UiEvent>,
    tag: String = "",
    emptyMessage: String? = null,
    emptyChecker: (T) -> Boolean = { it.isConsideredEmpty() },
) {
    onSuccess { data ->
        if (emptyChecker(data)) channel.sendEmpty(emptyMessage, tag)
        else channel.sendSuccess(data, tag)
    }.onFailure { e ->
        channel.sendFailure(message = e.message, cause = e, tag = tag)
    }
}

/**
 * 内置空判断逻辑，覆盖常见集合与字符串类型。
 *
 * - [Collection]、[Array] → [Collection.isEmpty] / [Array.isEmpty]
 * - [Map]                 → [Map.isEmpty]
 * - [String]              → [String.isBlank]（空字符串或纯空白均视为空）
 * - 其他类型              → false（视为非空，交由业务层自定义判断）
 */
internal fun <T> T.isConsideredEmpty(): Boolean = when (this) {
    is Collection<*> -> isEmpty()
    is Map<*, *>     -> isEmpty()
    is String        -> isBlank()
    is Array<*>      -> isEmpty()
    else             -> false
}

// ==================== SharedFlow<UiEvent> 广播发送扩展 ====================

/**
 * 向 [MutableSharedFlow]<[UiEvent]> 广播 [UiEvent.Result.Success] 事件。
 *
 * 在协程上下文中通过 `emit` 发送，遵循 SharedFlow 的缓冲溢出策略（默认 DROP_OLDEST）。
 *
 * @param data 成功数据
 * @param tag  操作来源标识，用于区分同一广播流中的多个操作
 */
suspend fun <T> MutableSharedFlow<UiEvent>.broadcastSuccess(data: T, tag: String = "") {
    emit(UiEvent.Result.Success(data = data, tag = tag))
}

/**
 * 向 [MutableSharedFlow]<[UiEvent]> 广播 [UiEvent.Result.Empty] 事件。
 *
 * @param message 空状态提示文案
 * @param tag     操作来源标识
 */
suspend fun MutableSharedFlow<UiEvent>.broadcastEmpty(message: String? = null, tag: String = "") {
    emit(UiEvent.Result.Empty(message = message, tag = tag))
}

/**
 * 向 [MutableSharedFlow]<[UiEvent]> 广播 [UiEvent.Result.Failure] 事件。
 *
 * @param message 错误描述
 * @param code    错误码
 * @param cause   原始异常
 * @param tag     操作来源标识
 */
suspend fun MutableSharedFlow<UiEvent>.broadcastFailure(
    message: String? = null,
    code: Int? = null,
    cause: Throwable? = null,
    tag: String = "",
) {
    emit(UiEvent.Result.Failure(message = message, code = code, cause = cause, tag = tag))
}

/**
 * 根据 [Result] 自动分发为对应的 [UiEvent.Result] 并广播至 [MutableSharedFlow]。
 *
 * 对应 Channel 版本的 [Result.sendTo]，语义相同，目标载体为 SharedFlow。
 *
 * 用法：
 * ```kotlin
 * runCatching { repository.follow(userId) }
 *     .broadcastTo(_followBroadcast, tag = "follow") { false }
 * // 关注操作结果类型为 Unit，永远视为非空，故 emptyChecker 直接返回 false
 * ```
 *
 * @param flow         目标 SharedFlow
 * @param tag          操作来源标识
 * @param emptyMessage 空状态提示文案
 * @param emptyChecker 自定义空判断，返回 true 则广播 Empty，否则广播 Success
 */
suspend fun <T> Result<T>.broadcastTo(
    flow: MutableSharedFlow<UiEvent>,
    tag: String = "",
    emptyMessage: String? = null,
    emptyChecker: (T) -> Boolean = { it.isConsideredEmpty() },
) {
    onSuccess { data ->
        if (emptyChecker(data)) flow.broadcastEmpty(emptyMessage, tag)
        else flow.broadcastSuccess(data, tag)
    }.onFailure { e ->
        flow.broadcastFailure(message = e.message, cause = e, tag = tag)
    }
}