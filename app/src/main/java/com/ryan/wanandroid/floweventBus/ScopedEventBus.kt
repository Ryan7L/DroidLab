package com.ryan.wanandroid.floweventBus

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass

// ══════════════════════════════════════════════════════════════════════════════
//  ScopedEventBus.kt — 命名作用域事件总线
//
//  核心特性：
//  · 每个 ScopedEventBus 拥有完全独立的 SharedFlow / Channel，
//    与全局总线及其他 Scope 的事件**互不干扰**
//  · 支持 Scope 内独立的拦截器链（不继承全局拦截器）
//  · 支持 Scope 生命周期管理：destroy() 后释放全部资源
//  · 全部事件均记录到共享的全局 EventLogger（携带 scope 名称）
//
//  获取实例：
//    val userBus = FlowEventBus.scope("user")    // 获取或创建
//    FlowEventBus.destroyScope("user")            // 销毁并释放资源
//
//  隔离保证：
//    FlowEventBus.scope("A").publish(event)   ← 只有订阅 scope "A" 的收到
//    FlowEventBus.scope("B").subscribe<T>()   ← 不会收到 scope "A" 的事件
//    FlowEventBus.subscribe<T>()              ← 不会收到任何 Scope 内的事件
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 命名作用域事件总线
 *
 * 不应直接构造，请通过 [FlowEventBus.scope] 工厂方法获取实例。
 *
 * @param scopeName 作用域唯一名称（大小写敏感）
 * @param logger    全局事件日志追踪器（Scope 事件也会被记录，tag 含 scope 名）
 */
class ScopedEventBus internal constructor(
    val scopeName: String,
    private val logger: EventLogger
) {

    // ══════════════════════════════════════════════════════════════════════════
    //  内部流与通道（与全局总线完全隔离的独立实例）
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Scope 内的广播流（Multicast）
     * 仅分发给当前 Scope 内的订阅者
     */
    @PublishedApi
    internal val _broadcastFlow = MutableSharedFlow<EventEnvelope<*>>(
        replay = 0,
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /**
     * Scope 内的粘性广播流
     * replay=1：新订阅者立即收到该 Scope 内最近一条同类型粘性事件
     */
    @PublishedApi
    internal val _stickyFlow = MutableSharedFlow<EventEnvelope<*>>(
        replay = 1,
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /**
     * Scope 内的单播通道表
     * key = 事件类型，value = Channel（容量 128，FIFO 竞争消费）
     */
    @PublishedApi
    internal val _unicastChannels = ConcurrentHashMap<KClass<*>, Channel<EventEnvelope<*>>>()

    // ══════════════════════════════════════════════════════════════════════════
    //  Scope 内独立的拦截器链
    //  （与全局拦截器链完全隔离；如需复用全局拦截器，业务层手动 addInterceptor）
    // ══════════════════════════════════════════════════════════════════════════

    private val _interceptors = mutableListOf<EventInterceptor>()

    // ══════════════════════════════════════════════════════════════════════════
    //  Scope 协程作用域
    //  SupervisorJob：子协程异常不影响其他子协程和 Scope 本身
    // ══════════════════════════════════════════════════════════════════════════

    private val _coroutineScope = CoroutineScope(
        SupervisorJob() +
            Dispatchers.Default +
            CoroutineName("EventBus-Scope[$scopeName]")
    )

    // 销毁标志（volatile 保证多线程可见性）
    @Volatile private var _isDestroyed = false

    // ══════════════════════════════════════════════════════════════════════════
    //  发布 API
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 在此 Scope 内发布广播事件
     *
     * @param event    业务事件对象
     * @param priority 优先级，默认 NORMAL
     * @param tag      自定义标签（便于日志过滤）
     */
    suspend fun <T : Any> publish(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) {
        checkNotDestroyed()
        val envelope = buildEnvelope(event, priority, DeliveryMode.BROADCAST, tag)
        val processed = runInterceptorChain(envelope) ?: return
        val start = System.currentTimeMillis()
        _broadcastFlow.emit(processed)
        logger.onDeliver(processed, _broadcastFlow.subscriptionCount.value,
            System.currentTimeMillis() - start)
    }

    /**
     * 非挂起发布（fire-and-forget）
     * 适合在点击回调等无法使用 suspend 的场景
     */
    fun <T : Any> publishSync(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) {
        _coroutineScope.launch { publish(event, priority, tag) }
    }

    /**
     * 在此 Scope 内发布粘性广播事件
     * 新订阅者会立即收到最近一条同类型粘性事件
     */
    suspend fun <T : Any> publishSticky(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) {
        checkNotDestroyed()
        val envelope = buildEnvelope(event, priority, DeliveryMode.STICKY, tag)
        val processed = runInterceptorChain(envelope) ?: return
        _stickyFlow.emit(processed)
        logger.onDeliver(processed, _stickyFlow.subscriptionCount.value, 0)
    }

    /**
     * 在此 Scope 内发布单播事件（一次性，FIFO 竞争消费）
     * 多个订阅者中只有一个能收到此事件
     */
    suspend fun <T : Any> publishOnce(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) {
        checkNotDestroyed()
        val envelope = buildEnvelope(event, priority, DeliveryMode.UNICAST, tag)
        val processed = runInterceptorChain(envelope) ?: return
        val channel = _unicastChannels.getOrPut(event::class) { Channel(capacity = 128) }
        channel.send(processed)
        logger.onDeliver(processed, 1, 0)
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  订阅 API
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 订阅此 Scope 内的广播事件（Multicast）
     * 仅接收通过 [publish] 发布到**此 Scope** 的事件
     */
    inline fun <reified T : Any> subscribe(): Flow<T> =
        _broadcastFlow
            .filter { it.payload is T && it.payload !is StickyCleared }
            .map { @Suppress("UNCHECKED_CAST") it.payload as T }

    /**
     * 订阅此 Scope 内的粘性广播事件
     * 立即收到该 Scope 内最近一条同类型粘性事件
     */
    inline fun <reified T : Any> subscribeSticky(): Flow<T> =
        _stickyFlow
            .filter { it.payload is T && it.payload !is StickyCleared }
            .map { @Suppress("UNCHECKED_CAST") it.payload as T }

    /**
     * 订阅此 Scope 内的单播事件（竞争消费，一条事件只有一个订阅者收到）
     */
    @Suppress("UNCHECKED_CAST")
    inline fun <reified T : Any> subscribeOnce(): Flow<T> {
        val channel = _unicastChannels.getOrPut(T::class) {
            Channel(capacity = 128)
        } as Channel<EventEnvelope<T>>
        return channel.receiveAsFlow()
            .filter { it.payload is T }
            .map { it.payload as T }
    }

    /**
     * 订阅携带完整元数据的信封（广播）
     * 需要读取 priority / tag / id / timestamp 时使用
     */
    inline fun <reified T : Any> subscribeEnvelope(): Flow<EventEnvelope<T>> =
        _broadcastFlow
            .filter { it.payload is T && it.payload !is StickyCleared }
            .map { @Suppress("UNCHECKED_CAST") it as EventEnvelope<T> }

    // ══════════════════════════════════════════════════════════════════════════
    //  粘性事件管理
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 清除此 Scope 内指定类型的粘性事件缓存
     *
     * 原理：向粘性流发布哨兵事件 [StickyCleared] 覆盖旧缓存；
     * 订阅侧已通过 filter 屏蔽哨兵，新订阅者不再收到旧事件。
     */
    fun <T : Any> clearSticky(clazz: KClass<T>) {
        _coroutineScope.launch {
            _stickyFlow.emit(
                EventEnvelope(
                    payload = StickyCleared(clazz),
                    priority = EventPriority.CRITICAL,
                    mode = DeliveryMode.STICKY,
                    scope = scopeName
                )
            )
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Scope 内拦截器管理
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 为此 Scope 添加独立拦截器
     * Scope 拦截器仅作用于此 Scope 内发布的事件，不影响全局总线
     */
    @Synchronized
    fun addInterceptor(interceptor: EventInterceptor) {
        _interceptors.add(interceptor)
        _interceptors.sortBy { it.order }
    }

    @Synchronized
    fun removeInterceptor(interceptor: EventInterceptor) {
        _interceptors.remove(interceptor)
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  生命周期
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 销毁此作用域，释放所有资源
     *
     * 调用后：
     * - 内部协程全部取消
     * - 所有 Channel 关闭（收到 Channel 的订阅者将收到 ClosedReceiveChannelException）
     * - 继续调用 publish/subscribe 会抛出 [IllegalStateException]
     *
     * 通常由 [FlowEventBus.destroyScope] 调用，不建议外部直接调用。
     */
    internal fun destroy() {
        _isDestroyed = true
        _coroutineScope.cancel(CancellationException("ScopedEventBus[$scopeName] destroyed"))
        _unicastChannels.values.forEach { it.close() }
        _unicastChannels.clear()
    }

    val isDestroyed: Boolean get() = _isDestroyed

    // ══════════════════════════════════════════════════════════════════════════
    //  内部工具
    // ══════════════════════════════════════════════════════════════════════════

    private fun <T : Any> buildEnvelope(
        event: T,
        priority: EventPriority,
        mode: DeliveryMode,
        tag: String?
    ) = EventEnvelope(event, priority, mode, scope = scopeName, tag = tag)

    private suspend fun runInterceptorChain(envelope: EventEnvelope<*>): EventEnvelope<*>? {
        val snapshot = synchronized(this) { _interceptors.toList() }
        if (snapshot.isEmpty()) return envelope
        val chain = RealInterceptorChain(envelope, snapshot)
        val result = chain.proceed(envelope)
        if (result == null) logger.onCancelled(envelope, "cancelled by scope[$scopeName] interceptor")
        return result
    }

    private fun checkNotDestroyed() {
        check(!_isDestroyed) {
            "ScopedEventBus[$scopeName] has already been destroyed. " +
                "Call FlowEventBus.scope(\"$scopeName\") to create a new one."
        }
    }

    override fun toString(): String =
        "ScopedEventBus(name=$scopeName, destroyed=$_isDestroyed)"
}