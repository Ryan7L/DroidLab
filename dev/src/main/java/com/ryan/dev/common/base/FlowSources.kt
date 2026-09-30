package com.ryan.dev.common.base

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * 一次性事件源：内部 [Channel] 缓冲。
 *
 * - 订阅前 [send] 的值进 buffer，不会丢
 * - 每个值只消费一次，`repeatOnLifecycle` 重启不会重放
 * - 适合：弹窗、Toast、导航、检查结果动作
 *
 * ```kotlin
 * // ViewModel 声明（一行）
 * val appVersionEvent = eventSource<Result<AppVersionModel>>()
 *
 * // 发射（ViewModel 内部方法调用）
 * appVersionEvent.send(result)
 *
 * // 订阅（UI）
 * vm.appVersionEvent.collectResult(scope) { ... }
 * ```
 *
 * 注意：[send] 暴露在实例上，约定 **只在 ViewModel 内调用**，
 * UI 层只 collect，不要向事件源发送。
 */
class EventSource<T>(capacity: Int = Channel.BUFFERED) : Flow<T> {

    private val channel = Channel<T>(capacity)
    private val flow = channel.receiveAsFlow()

    override suspend fun collect(collector: FlowCollector<T>) {
        flow.collect(collector)
    }

    /** 发射事件；buffer 满时挂起，保证不丢。 */
    suspend fun send(value: T) {
        channel.send(value)
    }
}

/**
 * 可恢复状态源：内部 [MutableStateFlow]。
 *
 * - 保留最新值，STOPPED → STARTED 重新订阅时自动补发
 * - 始终 conflate，只关心「现在是什么样」
 * - 适合：配置、开关、列表、用户信息等 UI 状态
 *
 * ```kotlin
 * val homeConfigState = stateSource<Result<HomeConfigModel>?>(null)
 *
 * homeConfigState.set(result)   // ViewModel 内写入
 * homeConfigState.value         // 同步读当前值
 *
 * vm.homeConfigState.filterNotNull().collectResult(scope) { ... }
 * ```
 */
class StateSource<T>(initial: T) : Flow<T> {

    private val state = MutableStateFlow(initial)

    /** 当前值。 */
    val value: T get() = state.value

    /** 写入新状态。 */
    fun set(value: T) {
        state.value = value
    }

    override suspend fun collect(collector: FlowCollector<T>) {
        state.collect(collector)
    }
}

/** 创建 [EventSource]。 */
fun <T> eventSource(capacity: Int = Channel.BUFFERED): EventSource<T> = EventSource(capacity)

/** 创建 [StateSource]。 */
fun <T> stateSource(initial: T): StateSource<T> = StateSource(initial)
