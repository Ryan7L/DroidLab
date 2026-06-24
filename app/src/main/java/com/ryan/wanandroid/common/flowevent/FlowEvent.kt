package com.ryan.wanandroid.common.flowevent

import android.util.Log
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import java.util.concurrent.ConcurrentHashMap

// ─────────────────────────────────────────────────────────────────────────────
// 1. 事件基类（可选，建议所有事件继承）
// ─────────────────────────────────────────────────────────────────────────────

/**
 * 所有事件的标记接口。
 * 不强制继承，但继承后可以使用类型安全的 filterIsInstance 订阅。
 */
interface FlowEvent

/**
 * 粘性事件标记接口。
 * 实现此接口的事件，新订阅者加入时会立即收到最后一条。
 * 原理：对应 MutableSharedFlow(replay = 1)
 */
interface StickyEvent : FlowEvent


// ─────────────────────────────────────────────────────────────────────────────
// 2. 核心 Bus 抽象基类
// ─────────────────────────────────────────────────────────────────────────────

/**
 * FlowEventBus 泛型基类。
 *
 * @param T          事件类型上界
 * @param replay     新订阅者能收到几条历史事件（0 = 普通事件，1 = 粘性事件）
 * @param capacity   额外缓冲容量，防止发送方阻塞
 * @param overflow   缓冲区溢出策略
 * @param tag        日志 TAG，null 表示不打日志
 */
abstract class FlowEventBus<T : Any>(
    private val replay: Int = 0,
    private val capacity: Int = 64,
    private val overflow: BufferOverflow = BufferOverflow.DROP_OLDEST,
    private val tag: String? = null
) {

    private val _events = MutableSharedFlow<T>(
        replay = replay,
        extraBufferCapacity = capacity,
        onBufferOverflow = overflow
    )

    /** 对外只暴露只读 Flow */
    val events: SharedFlow<T> = _events.asSharedFlow()

    // ── 发送 ──────────────────────────────────────────────────────────────────

    /**
     * 非挂起发送（fire-and-forget）。
     * 任意线程 / 非协程环境均可调用。
     * @return true=进入缓冲区或被消费，false=缓冲区满且无法投递（DROP_OLDEST 时通常不会返回 false）
     */
    fun tryPost(event: T): Boolean {
        log("tryPost → $event")
        return _events.tryEmit(event)
    }

    /**
     * 挂起发送（协程内调用）。
     * 缓冲区满时会挂起，直到有空间为止（配合 SUSPEND 策略使用）。
     */
    suspend fun post(event: T) {
        log("post → $event")
        _events.emit(event)
    }

    // ── 订阅 ──────────────────────────────────────────────────────────────────

    /**
     * 按具体类型精确订阅，无需在 collect 里写 when/is 判断。
     * 示例：bus.on<LoginEvent.NotLogin>().collect { ... }
     */
    inline fun <reified R : T> on(): Flow<R> =
        events.filterIsInstance<R>()
            .onEach { log("deliver[${R::class.simpleName}] → $it") }

    /**
     * 带条件过滤的订阅。
     * 示例：bus.onWhen<LoginEvent.TokenExpired> { it.code == 401 }.collect { ... }
     */
    inline fun <reified R : T> onWhen(crossinline predicate: (R) -> Boolean): Flow<R> =
        on<R>().filter { predicate(it) }

    /**
     * 订阅并映射结果，减少调用方样板代码。
     * 示例：bus.onMap<LoginEvent.TokenExpired, Int> { it.code }.collect { code -> }
     */
    inline fun <reified R : T, M> onMap(crossinline transform: (R) -> M): Flow<M> =
        on<R>().map { transform(it) }

    // ── 粘性事件 ──────────────────────────────────────────────────────────────

    /**
     * 获取最近一条粘性事件（replay >= 1 时有效，否则返回 null）。
     */
    fun lastEvent(): T? = _events.replayCache.lastOrNull()

    /**
     * 清除粘性缓存（需要 replay >= 1）。
     * 通过重置 replay 缓存的唯一方式是发送一个"重置事件"，
     * 此处提供便捷函数，由子类决定如何定义重置事件。
     */
    fun resetStickyCache(resetEvent: T) {
        tryPost(resetEvent)
    }

    // ── 订阅者数量 ────────────────────────────────────────────────────────────

    /** 当前活跃订阅者数量（用于调试） */
    val subscriberCount: Int get() = _events.subscriptionCount.value

    // ── 日志 ─────────────────────────────────────────────────────────────────

    fun log(msg: String) {
        tag?.let { Log.d(it, "[${this::class.simpleName}] $msg") }
    }
}


// ─────────────────────────────────────────────────────────────────────────────
// 3. 普通事件 Bus（replay=0）
// ─────────────────────────────────────────────────────────────────────────────

abstract class NormalEventBus<T : Any>(
    tag: String? = null
) : FlowEventBus<T>(
    replay = 0,
    capacity = 64,
    overflow = BufferOverflow.DROP_OLDEST,
    tag = tag
)


// ─────────────────────────────────────────────────────────────────────────────
// 4. 粘性事件 Bus（replay=1，新订阅者立刻收到最后一条）
// ─────────────────────────────────────────────────────────────────────────────

abstract class StickyEventBus<T : Any>(
    tag: String? = null
) : FlowEventBus<T>(
    replay = 1,
    capacity = 64,
    overflow = BufferOverflow.DROP_OLDEST,
    tag = tag
)


// ─────────────────────────────────────────────────────────────────────────────
// 5. 全局多 Bus 注册表（按事件类型动态创建，类似 EventBus.getDefault()）
// ─────────────────────────────────────────────────────────────────────────────

/**
 * 全局事件总线注册表。
 * 无需手动定义 object Bus，直接用事件类型作为 key 动态分发。
 *
 * 使用方式：
 *   // 发送
 *   FlowBusRegistry.tryPost(UserLoggedOut)
 *
 *   // 订阅
 *   FlowBusRegistry.on<UserLoggedOut>().collect { ... }
 */
object FlowBusRegistry {

    // key = 事件 Class，value = 对应的 SharedFlow（通道）
    private val busMap = ConcurrentHashMap<Class<*>, MutableSharedFlow<Any>>()

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> flowOf(clazz: Class<T>, sticky: Boolean): MutableSharedFlow<T> {
        return busMap.getOrPut(clazz) {
            MutableSharedFlow<Any>(
                replay = if (sticky) 1 else 0,
                extraBufferCapacity = 64,
                onBufferOverflow = BufferOverflow.DROP_OLDEST
            )
        } as MutableSharedFlow<T>
    }

    /** 发送事件（非挂起） */
    inline fun <reified T : Any> tryPost(event: T, sticky: Boolean = event is StickyEvent): Boolean =
        flowOf(T::class.java, sticky).tryEmit(event)

    /** 发送事件（挂起） */
    suspend inline fun <reified T : Any> post(event: T, sticky: Boolean = event is StickyEvent) =
        flowOf(T::class.java, sticky).emit(event)

    /** 按类型订阅 */
    inline fun <reified T : Any> on(sticky: Boolean = false): Flow<T> =
        flowOf(T::class.java, sticky).asSharedFlow()

    /** 获取最后一条粘性事件 */
    inline fun <reified T : Any> lastEvent(): T? =
        flowOf(T::class.java, true).replayCache.lastOrNull()

    /** 清除某类型的所有缓存 */
    fun clear(clazz: Class<*>) = busMap.remove(clazz)
    inline fun <reified T : Any> clear() = clear(T::class.java)
}