package com.ryan.droidlab.core.base.mvvm.vm

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * 网络请求结果事件，用于 ViewModel → UI 的一次性结果分发。
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 设计定位
 * ─────────────────────────────────────────────────────────────────────
 *
 * [UiEvent] 只承载"一次请求的三种结果"，不负责导航、Toast、弹窗等 UI 指令。
 * 与 [UiState] 的区别：
 *   - [UiState]  描述"页面当前处于什么状态"，持久存在，重订阅可重放
 *   - [UiEvent]  描述"这次操作的结果是什么"，消费一次即失效
 *
 * 典型用途：
 *   - 表单提交 / 编辑保存的结果回调
 *   - 点赞、收藏、删除等操作的成功 / 失败通知
 *   - 任何"操作完成后触发一次性 UI 响应"的场景
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 与 UiState 的配合关系
 * ─────────────────────────────────────────────────────────────────────
 *
 *   操作结束后，页面是否需要持续展示新状态？
 *     ├─ 是（如列表刷新后展示新数据）→ 用 UiState
 *     └─ 否（如点赞后弹 Toast）       → 用 UiEvent
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 传输载体选择
 * ─────────────────────────────────────────────────────────────────────
 *
 *   只有一个消费者（当前页面）→ Channel<UiEvent<T>>
 *   多个消费者同时需要感知    → SharedFlow<UiEvent<T>>
 *
 * @param T 成功时携带的业务数据类型
 */
sealed class UiEvent<out T> {
    
    /**
     * 请求成功，携带业务数据。
     *
     * @param data 业务数据
     * @param tag  操作来源标识，用于区分同一通道中多个不同请求的结果
     */
    data class Success<T>(
        val data: T,
        val tag: String = "",
    ) : UiEvent<T>()
    
    /**
     * 请求成功，但数据为空（如列表为空、搜索无结果）。
     *
     * @param message 空态提示文案，如"暂无数据"
     * @param tag     操作来源标识
     */
    data class Empty(
        val message: String? = null,
        val tag: String = "",
    ) : UiEvent<Nothing>()
    
    /**
     * 请求失败或发生异常。
     *
     * @param message 错误描述，可直接展示给用户
     * @param code    业务错误码或 HTTP 状态码
     * @param tag     操作来源标识
     * @param cause   原始异常，标记 [@Transient] 使其不参与 equals / hashCode / copy
     */
    data class Failure(
        val message: String? = null,
        val code: Int? = null,
        val tag: String = "",
        @Transient val cause: Throwable? = null,
    ) : UiEvent<Nothing>()
}

// ==================== 链式扩展 ====================

/**
 * 当事件为 [UiEvent.Success] 时执行 [block]，支持链式调用。
 *
 * 用法：
 * ```kotlin
 * event.onSuccess { showList(it.data) }
 *      .onEmpty   { showEmpty(it.message) }
 *      .onFailure { showError(it.message) }
 * ```
 */
fun <T> UiEvent<T>.onSuccess(block: (UiEvent.Success<T>) -> Unit): UiEvent<T> {
    if (this is UiEvent.Success) block(this)
    return this
}

/**
 * 当事件为 [UiEvent.Empty] 时执行 [block]，支持链式调用。
 */
fun <T> UiEvent<T>.onEmpty(block: (UiEvent.Empty) -> Unit): UiEvent<T> {
    if (this is UiEvent.Empty) block(this)
    return this
}

/**
 * 当事件为 [UiEvent.Failure] 时执行 [block]，支持链式调用。
 */
fun <T> UiEvent<T>.onFailure(block: (UiEvent.Failure) -> Unit): UiEvent<T> {
    if (this is UiEvent.Failure) block(this)
    return this
}

/** 当前是否为成功事件 */
val <T> UiEvent<T>.isSuccess: Boolean get() = this is UiEvent.Success

/** 当前是否为空事件 */
val <T> UiEvent<T>.isEmpty: Boolean get() = this is UiEvent.Empty

/** 当前是否为失败事件 */
val <T> UiEvent<T>.isFailure: Boolean get() = this is UiEvent.Failure

/**
 * 安全获取成功数据，非 [UiEvent.Success] 时返回 null。
 */
fun <T> UiEvent<T>.dataOrNull(): T? = (this as? UiEvent.Success)?.data

/**
 * 用于 when 表达式的穷举辅助属性，强制处理所有分支。
 *
 * 用法：
 * ```kotlin
 * when (event.exhaustive) {
 *     is UiEvent.Success -> showList(event.data)
 *     is UiEvent.Empty   -> showEmpty(event.message)
 *     is UiEvent.Failure -> showError(event.message)
 * }
 * ```
 */
val <T> UiEvent<T>.exhaustive get() = this

// ==================== Channel<UiEvent<T>> 发送扩展 ====================

/**
 * 向 [Channel] 发送 [UiEvent.Success] 事件。
 *
 * @param data 成功数据
 * @param tag  操作来源标识
 */
suspend fun <T> Channel<UiEvent<T>>.sendSuccess(data: T, tag: String = "") {
    send(UiEvent.Success(data, tag))
}

/**
 * 向 [Channel] 发送 [UiEvent.Empty] 事件。
 *
 * @param message 空态提示文案
 * @param tag     操作来源标识
 */
suspend fun <T> Channel<UiEvent<T>>.sendEmpty(message: String? = null, tag: String = "") {
    send(UiEvent.Empty(message, tag))
}

/**
 * 向 [Channel] 发送 [UiEvent.Failure] 事件。
 *
 * @param message 错误描述
 * @param code    错误码
 * @param cause   原始异常
 * @param tag     操作来源标识
 */
suspend fun <T> Channel<UiEvent<T>>.sendFailure(
    message: String? = null,
    code: Int? = null,
    cause: Throwable? = null,
    tag: String = "",
) {
    send(UiEvent.Failure(message, code, tag, cause))
}

/**
 * 将 Kotlin [Result] 自动分发为对应的 [UiEvent] 并发送到 [Channel]。
 *
 * 判断逻辑：
 * - [emptyChecker] 返回 true  → [UiEvent.Empty]
 * - [emptyChecker] 返回 false → [UiEvent.Success]
 * - 异常                      → [UiEvent.Failure]
 *
 * 用法：
 * ```kotlin
 * viewModelScope.launch {
 *     runCatching { repository.fetchList() }
 *         .sendTo(_eventChannel, tag = "fetch", emptyMessage = "暂无数据")
 * }
 * ```
 *
 * @param channel      目标 Channel
 * @param tag          操作来源标识
 * @param emptyMessage 空态提示文案
 * @param emptyChecker 自定义空判断，true → Empty；默认见 [isConsideredEmpty]
 */
suspend fun <T> Result<T>.sendTo(
    channel: Channel<UiEvent<T>>,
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

// ==================== SharedFlow<UiEvent<T>> 广播发送扩展 ====================

/**
 * 向 [MutableSharedFlow] 广播 [UiEvent.Success] 事件。
 *
 * 遵循 SharedFlow 的缓冲溢出策略（默认 DROP_OLDEST），发送方不会挂起。
 *
 * @param data 成功数据
 * @param tag  操作来源标识
 */
suspend fun <T> MutableSharedFlow<UiEvent<T>>.broadcastSuccess(data: T, tag: String = "") {
    emit(UiEvent.Success(data = data, tag = tag))
}

/**
 * 向 [MutableSharedFlow] 广播 [UiEvent.Empty] 事件。
 *
 * @param message 空态提示文案
 * @param tag     操作来源标识
 */
suspend fun <T> MutableSharedFlow<UiEvent<T>>.broadcastEmpty(
    message: String? = null,
    tag: String = "",
) {
    emit(UiEvent.Empty(message = message, tag = tag))
}

/**
 * 向 [MutableSharedFlow] 广播 [UiEvent.Failure] 事件。
 *
 * @param message 错误描述
 * @param code    错误码
 * @param cause   原始异常
 * @param tag     操作来源标识
 */
suspend fun <T> MutableSharedFlow<UiEvent<T>>.broadcastFailure(
    message: String? = null,
    code: Int? = null,
    cause: Throwable? = null,
    tag: String = "",
) {
    emit(UiEvent.Failure(message = message, code = code, cause = cause, tag = tag))
}

/**
 * 将 Kotlin [Result] 自动分发为对应的 [UiEvent] 并广播至 [MutableSharedFlow]。
 *
 * 对应 Channel 版本的 [Result.sendTo]，语义相同，目标载体为 SharedFlow。
 *
 * 用法：
 * ```kotlin
 * viewModelScope.launch {
 *     runCatching { repository.follow(userId) }
 *         .broadcastTo(_followBroadcast, tag = "follow") { false }
 *     // Unit 类型永远非空，故 emptyChecker 直接返回 false
 * }
 * ```
 *
 * @param flow         目标 SharedFlow
 * @param tag          操作来源标识
 * @param emptyMessage 空态提示文案
 * @param emptyChecker 自定义空判断，true → Empty；默认见 [isConsideredEmpty]
 */
suspend fun <T> Result<T>.broadcastTo(
    flow: MutableSharedFlow<UiEvent<T>>,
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

// ==================== 内置空判断 ====================

/**
 * 内置空判断逻辑，覆盖常见集合与字符串类型。
 *
 * | 类型                        | 空条件             |
 * |-----------------------------|--------------------|
 * | [Collection] / [Array]      | isEmpty()          |
 * | [Map]                       | isEmpty()          |
 * | [String]                    | isBlank()          |
 * | 其他类型（含 Unit / 对象）  | 永远视为非空       |
 *
 * ⚠️ 业务对象（如 data class）永远返回 false，需传入自定义 emptyChecker。
 */
internal fun <T> T.isConsideredEmpty(): Boolean = when (this) {
    is Collection<*> -> isEmpty()
    is Map<*, *>     -> isEmpty()
    is String        -> isBlank()
    is Array<*>      -> isEmpty()
    else             -> false
}