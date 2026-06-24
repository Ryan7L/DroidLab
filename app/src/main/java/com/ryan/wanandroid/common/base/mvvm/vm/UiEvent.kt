package com.ryan.wanandroid.common.base.mvvm.vm

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * 网络请求结果事件，用于 ViewModel → UI 的一次性结果分发。
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 设计定位
 * ─────────────────────────────────────────────────────────────────────
 *
 * [UiEvent] 只承载"一次请求的两种结果"，不负责导航、Toast、弹窗等 UI 指令。
 * 与 [UiState] 的区别：
 *   - [UiState]  描述"页面当前处于什么状态"，持久存在，重订阅可重放
 *   - [UiEvent]  描述"这次操作的结果是什么"，消费一次即失效
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 四种解包模式
 * ─────────────────────────────────────────────────────────────────────
 *
 * | 扩展函数  | 触发条件                        |
 * |-----------|---------------------------------|
 * | onSuccess | 请求成功（不区分 data 是否为空）|
 * | onData    | 请求成功 且 data != null        |
 * | onEmpty   | 请求成功 且 data == null        |
 * | onFailure | 请求失败或发生异常              |
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 空的判断职责在 ViewModel
 * ─────────────────────────────────────────────────────────────────────
 *
 * "数据是否为空"属于业务逻辑，由 ViewModel 在发送前决定，UI 只负责渲染：
 *
 * ```kotlin
 * // ViewModel
 * val list = repository.fetchList()
 * channel.sendSuccess(list.takeIf { it.isNotEmpty() })
 *
 * // UI
 * event.onSuccess { dismissDialog() }
 *      .onData    { showList(it) }   // it: T，编译器保证非 null
 *      .onEmpty   { showEmpty() }
 *      .onFailure { showError(it.message) }
 * ```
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
     * 请求成功。
     *
     * [data] 为 null 表示业务上的"空"（如空列表、无结果），
     * 由 ViewModel 在发送前通过 `takeIf` 等方式决定，UI 无需关心判断逻辑。
     *
     * @param data 业务数据，null 表示空
     * @param tag  操作来源标识，用于区分同一通道中多个不同请求的结果
     */
    data class Success<T>(
        val data: T?,
        val tag: String = "",
    ) : UiEvent<T>()
    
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

// ==================== 链式解包扩展 ====================

/**
 * 当事件为 [UiEvent.Success] 时执行 [block]，**不区分 data 是否为 null**，支持链式调用。
 *
 * 典型用途：在拿到成功结果后统一做一次性操作（如关闭 Dialog），
 * 再交由 [onData] / [onEmpty] 处理数据。
 */
fun <T> UiEvent<T>.onSuccess(block: (UiEvent.Success<T>) -> Unit): UiEvent<T> {
    if (this is UiEvent.Success) block(this)
    return this
}

/**
 * 当事件为 [UiEvent.Success] 且 **data != null** 时执行 [block]，支持链式调用。
 *
 * block 参数类型为 `T & Any`，编译器保证非 null，无需在 block 内部再判空。
 */
fun <T> UiEvent<T>.onData(block: (T & Any) -> Unit): UiEvent<T> {
    if (this is UiEvent.Success) {
        val data = this.data
        if (data != null) block(data)
    }
    return this
}

/**
 * 当事件为 [UiEvent.Success] 且 **data == null** 时执行 [block]，支持链式调用。
 */
fun <T> UiEvent<T>.onEmpty(block: (UiEvent.Success<T>) -> Unit): UiEvent<T> {
    if (this is UiEvent.Success && this.data == null) block(this)
    return this
}

/**
 * 当事件为 [UiEvent.Failure] 时执行 [block]，支持链式调用。
 */
fun <T> UiEvent<T>.onFailure(block: (UiEvent.Failure) -> Unit): UiEvent<T> {
    if (this is UiEvent.Failure) block(this)
    return this
}

// ==================== 状态判断属性 ====================

/** 当前是否为成功事件 */
val <T> UiEvent<T>.isSuccess: Boolean get() = this is UiEvent.Success

/** 当前是否为失败事件 */
val <T> UiEvent<T>.isFailure: Boolean get() = this is UiEvent.Failure

/**
 * 安全获取成功数据，非 [UiEvent.Success] 或 data 为 null 时返回 null。
 */
fun <T> UiEvent<T>.dataOrNull(): T? = (this as? UiEvent.Success)?.data

fun <T> UiEvent<T>.tag(): String = (this as? UiEvent.Success)?.tag ?: ""

/**
 * 用于 when 表达式的穷举辅助属性，强制处理所有分支。
 *
 * 用法：
 * ```kotlin
 * when (event.exhaustive) {
 *     is UiEvent.Success -> { }
 *     is UiEvent.Failure -> showError(event.message)
 * }
 * ```
 */
val <T> UiEvent<T>.exhaustive get() = this

val <T> UiEvent<T>.result get() = when(exhaustive){
    is UiEvent.Success<*> -> Result.success(dataOrNull())
    is UiEvent.Failure -> Result.failure(Exception())
}

// ==================== Channel<UiEvent<T>> 发送扩展 ====================

/**
 * 向 [Channel] 发送 [UiEvent.Success] 事件。
 *
 * 发送空数据示例：
 * ```kotlin
 * // 列表为空时发 null，UI 侧 onEmpty 接收
 * channel.sendSuccess(list.takeIf { it.isNotEmpty() })
 * ```
 *
 * @param data 业务数据，null 表示空
 * @param tag  操作来源标识
 */
suspend fun <T> Channel<UiEvent<T>>.sendSuccess(data: T?, tag: String = "") {
    send(UiEvent.Success(data, tag))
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
 * 用法：
 * ```kotlin
 * viewModelScope.launch {
 *     runCatching { repository.fetchList() }
 *         .sendTo(_eventChannel, tag = "fetch") { it.takeIf(List<*>::isNotEmpty) }
 * }
 * ```
 *
 * @param channel     目标 Channel
 * @param tag         操作来源标识
 * @param transformer 在发送前对成功数据做转换，返回 null 则 UI 侧触发 [onEmpty]；
 *                    默认直接透传原始数据
 */
suspend fun <T> Result<T>.sendTo(
    channel: Channel<UiEvent<T>>,
    tag: String = "",
    transformer: (T) -> T? = { it },
) {
    onSuccess { data -> channel.sendSuccess(transformer(data), tag) }
        .onFailure { e -> channel.sendFailure(message = e.message, cause = e, tag = tag) }
}

// ==================== SharedFlow<UiEvent<T>> 广播发送扩展 ====================

/**
 * 向 [MutableSharedFlow] 广播 [UiEvent.Success] 事件。
 *
 * @param data 业务数据，null 表示空
 * @param tag  操作来源标识
 */
suspend fun <T> MutableSharedFlow<UiEvent<T>>.broadcastSuccess(data: T?, tag: String = "") {
    emit(UiEvent.Success(data = data, tag = tag))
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
 * @param flow        目标 SharedFlow
 * @param tag         操作来源标识
 * @param transformer 在发送前对成功数据做转换，返回 null 则 UI 侧触发 [onEmpty]；
 *                    默认直接透传原始数据
 */
suspend fun <T> Result<T>.broadcastTo(
    flow: MutableSharedFlow<UiEvent<T>>,
    tag: String = "",
    transformer: (T) -> T? = { it },
) {
    onSuccess { data -> flow.broadcastSuccess(transformer(data), tag) }
        .onFailure { e -> flow.broadcastFailure(message = e.message, cause = e, tag = tag) }
}