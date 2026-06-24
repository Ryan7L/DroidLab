package com.ryan.devdroid.core.floweventBus

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.PriorityBlockingQueue
import kotlin.reflect.KClass

// ══════════════════════════════════════════════════════════════════════════════
//  ScopedEventBus.kt — 命名作用域事件总线
//
//  ScopedEventBus 与 FlowEventBus 的关系：
//  ┌─────────────────────────────────────────────────────────────────────┐
//  │  FlowEventBus（全局单例）                                            │
//  │    ├─ _broadcastFlow（全局广播）                                      │
//  │    ├─ _stickyFlows（全局粘性，按类型）                                 │
//  │    ├─ _unicastChannels（全局单播，按类型）                              │
//  │    └─ _scopes                                                       │
//  │         ├─ "order"  → ScopedEventBus（独立的三套 Flow/Channel）       │
//  │         ├─ "payment"→ ScopedEventBus（独立的三套 Flow/Channel）       │
//  │         └─ ...                                                      │
//  └─────────────────────────────────────────────────────────────────────┘
//
//  Scope 内的事件不会泄露到全局总线，全局总线的事件也不会流入 Scope，
//  实现完全隔离的模块间事件通信。
//
//  修复记录（相对原版）：
//  [Fix-2] getOrPut 竞态：_unicastChannels 改用 computeIfAbsent（原子操作）
//  [Fix-3] 粘性事件多类型覆盖：_stickyFlow 改为 Map<KClass, SharedFlow(replay=1)>
//  [Fix-4] clearSticky 绕过拦截链：改走 enqueue() 经完整拦截链后分发
//  [Fix-5] 不支持优先级：引入独立 PriorityBlockingQueue + 调度协程，
//          Scoped 事件现与全局总线一致，priority 参数真正生效
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 命名作用域事件总线
 *
 * 每个 ScopedEventBus 实例拥有完全独立的三套传输层（广播/粘性/单播），
 * 独立的拦截器链、独立的优先级队列和独立的调度协程。
 *
 * **不应直接构造**，请通过 [FlowEventBus.scope] 工厂方法获取实例：
 * ```kotlin
 * val orderBus = FlowEventBus.scope("order")
 * orderBus.publish(OrderCreatedEvent(...))
 * ```
 *
 * 生命周期管理：
 * ```kotlin
 * // 页面/模块销毁时释放资源
 * FlowEventBus.destroyScope("order")
 * ```
 *
 * @param scopeName Scope 唯一名称（大小写敏感），由 [FlowEventBus._scopes] 管理
 * @param logger    全局事件日志追踪器（Scope 事件共享全局日志，scope 字段标识来源）
 */
class ScopedEventBus internal constructor(
    val scopeName: String,
    private val logger: EventLogger
) {
    
    // ══════════════════════════════════════════════════════════════════════════
    //  底层传输（与全局总线完全隔离的独立实例）
    //  三套传输层的参数与全局总线保持一致，但 extraBufferCapacity 略小（128 vs 256），
    //  因为 Scope 通常事件量小于全局总线。
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * Scope 内广播流（BROADCAST 模式）
     * replay=0，事件不缓存，只有订阅时刻之后的事件才能收到。
     * @PublishedApi 允许 inline 函数（subscribe 等）访问
     */
    @PublishedApi
    internal val _broadcastFlow = MutableSharedFlow<EventEnvelope<*>>(
        replay = 0,
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    
    /**
     * Scope 内粘性流表（STICKY 模式），按事件类型分桶存储
     *
     * [Fix-3] 与全局总线一致，每种类型独立 SharedFlow(replay=1)，
     * 防止不同类型粘性事件互相覆盖缓存。
     */
    @PublishedApi
    internal val _stickyFlows = ConcurrentHashMap<KClass<*>, MutableSharedFlow<EventEnvelope<*>>>()
    
    /**
     * Scope 内单播通道表（UNICAST 模式），按事件类型分桶存储
     *
     * [Fix-2] 使用 computeIfAbsent 原子操作，防止并发创建多个 Channel 实例。
     */
    @PublishedApi
    internal val _unicastChannels = ConcurrentHashMap<KClass<*>, Channel<EventEnvelope<*>>>()
    
    // ══════════════════════════════════════════════════════════════════════════
    //  [Fix-5] Scope 内独立的优先级调度器
    //
    //  原版 ScopedEventBus 直接 emit/send 到 Flow/Channel，
    //  priority 参数被完全忽略，高优先级事件与低优先级事件按发布时间先后分发。
    //
    //  修复：引入与全局总线相同的 PriorityBlockingQueue + 调度协程机制，
    //  Scope 内事件也按 EventPriority.level 排序调度。
    // ══════════════════════════════════════════════════════════════════════════
    
    /** Scope 内事件优先级队列（最小堆，高 level 先出队） */
    private val _priorityQueue = PriorityBlockingQueue<EventEnvelope<*>>()
    
    // ══════════════════════════════════════════════════════════════════════════
    //  Scope 内独立的拦截器链
    //  注意：此拦截器链独立于全局总线的拦截器链，两者互不影响。
    //  如需在 Scope 内添加拦截器，调用 [addInterceptor]（不影响全局）。
    // ══════════════════════════════════════════════════════════════════════════
    
    /** Scope 内拦截器列表，通过 [addInterceptor] 添加，按 order 升序排列 */
    private val _interceptors = mutableListOf<EventInterceptor>()
    
    // ══════════════════════════════════════════════════════════════════════════
    //  Scope 协程作用域
    //  独立于全局 _dispatcherScope，销毁 Scope 时只取消本 Scope 的协程。
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * Scope 内协程作用域
     *
     * - SupervisorJob：子协程（调度协程）失败不影响 Scope 存活
     * - Dispatchers.Default：使用默认线程池
     * - CoroutineName：调试时可识别是哪个 Scope 的协程
     */
    private val _coroutineScope = CoroutineScope(
        SupervisorJob() +
                Dispatchers.Default +
                CoroutineName("EventBus-Scope[$scopeName]")
    )
    
    /** Scope 是否已被销毁（volatile 保证多线程可见性） */
    @Volatile private var _isDestroyed = false
    
    init {
        startPriorityDispatcher()
    }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  [Fix-5] Scope 内优先级调度协程
    //  实现与全局总线的 startPriorityDispatcher 完全对称
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 启动 Scope 内优先级调度协程。
     *
     * 与全局总线 [FlowEventBus.startPriorityDispatcher] 逻辑完全一致：
     * - [Fix-1] runInterruptible 包裹 take()，支持协程取消时中断阻塞线程
     * - 调度线程（IO）和分发线程（Default）分离
     */
    private fun startPriorityDispatcher() {
        _coroutineScope.launch(Dispatchers.IO) {
            while (isActive) {
                val envelope = runInterruptible {
                    _priorityQueue.take()
                }
                withContext(Dispatchers.Default) {
                    dispatchEnvelope(envelope)
                }
            }
        }
    }
    
    /**
     * 将信封分发到 Scope 内对应的传输层。
     *
     * 逻辑与全局总线 dispatchEnvelope 完全对称，
     * 但操作的是 Scope 内部的 _broadcastFlow/_stickyFlows/_unicastChannels，
     * 事件不会流入全局总线。
     */
    private suspend fun dispatchEnvelope(envelope: EventEnvelope<*>) {
        val start = System.currentTimeMillis()
        when (envelope.mode) {
            DeliveryMode.BROADCAST -> {
                _broadcastFlow.emit(envelope)
                logger.onDeliver(envelope, _broadcastFlow.subscriptionCount.value,
                    System.currentTimeMillis() - start)
            }
            DeliveryMode.STICKY -> {
                val flow = getOrCreateStickyFlow(envelope.payload::class)
                flow.emit(envelope)
                logger.onDeliver(envelope, flow.subscriptionCount.value,
                    System.currentTimeMillis() - start)
            }
            DeliveryMode.UNICAST -> {
                // [Fix-2] computeIfAbsent 原子创建
                val channel = _unicastChannels.computeIfAbsent(envelope.payload::class) {
                    Channel(capacity = 128)
                }
                channel.send(envelope)
                logger.onDeliver(envelope, 1, System.currentTimeMillis() - start)
            }
        }
    }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  发布 API
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 在此 Scope 内广播发布事件。
     *
     * 事件仅在此 Scope 内分发，不影响全局总线或其他 Scope。
     * 经过 Scope 内拦截链后，按 priority 排序调度（[Fix-5]）。
     *
     * @throws IllegalStateException 若此 Scope 已被 [destroy] 销毁
     */
    suspend fun <T : Any> publish(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) {
        checkNotDestroyed()
        val envelope = buildEnvelope(event, priority, DeliveryMode.BROADCAST, tag)
        enqueue(envelope)
    }
    
    /**
     * 非挂起版广播发布（在 Scope 内部协程中异步执行）
     *
     * 适用于无法调用挂起函数的场景，实际发布异步进行。
     */
    fun <T : Any> publishSync(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) { _coroutineScope.launch { publish(event, priority, tag) } }
    
    /**
     * 在此 Scope 内发布粘性广播事件。
     *
     * 新订阅者加入时立即收到该类型最近一条事件（Scope 内粘性，不影响全局）。
     */
    suspend fun <T : Any> publishSticky(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) {
        checkNotDestroyed()
        val envelope = buildEnvelope(event, priority, DeliveryMode.STICKY, tag)
        enqueue(envelope)
    }
    
    /**
     * 在此 Scope 内发布单播事件。
     *
     * 只有一个订阅者能消费（Scope 内竞争消费，不影响全局单播 Channel）。
     */
    suspend fun <T : Any> publishOnce(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) {
        checkNotDestroyed()
        val envelope = buildEnvelope(event, priority, DeliveryMode.UNICAST, tag)
        enqueue(envelope)
    }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  订阅 API
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 订阅此 Scope 内的广播事件，返回 payload Flow。
     *
     * 注意：[StickyCleared] 哨兵信封在此处不应出现（BROADCAST 模式），
     * filter 中包含 `!is StickyCleared` 仅作防御性保护。
     */
    inline fun <reified T : Any> subscribe(): Flow<T> =
        _broadcastFlow
            .filter { it.payload is T && it.payload !is StickyCleared }
            .map { @Suppress("UNCHECKED_CAST") it.payload as T }
    
    /**
     * 订阅此 Scope 内的粘性广播事件，返回 payload Flow。
     *
     * [Fix-3] 从该类型对应的独立 SharedFlow 订阅，不受其他类型粘性事件干扰。
     */
    inline fun <reified T : Any> subscribeSticky(): Flow<T> {
        val flow = getOrCreateStickyFlow(T::class)
        return flow
            .filter { it.payload is T && it.payload !is StickyCleared }
            .map { @Suppress("UNCHECKED_CAST") it.payload as T }
    }
    
    /**
     * 订阅此 Scope 内的单播事件，返回 payload Flow。
     *
     * [Fix-2] computeIfAbsent 原子创建 Channel，防止并发订阅时创建多个实例。
     */
    @Suppress("UNCHECKED_CAST")
    inline fun <reified T : Any> subscribeOnce(): Flow<T> {
        val channel = _unicastChannels.computeIfAbsent(T::class) {
            Channel(capacity = 128)
        } as Channel<EventEnvelope<T>>
        return channel.receiveAsFlow()
            .filter { it.payload is T }
            .map { it.payload as T }
    }
    
    /**
     * 订阅此 Scope 内的广播事件，返回包含完整元数据的 [EventEnvelope] Flow。
     *
     * 需要读取 priority、tag、timestamp 等元数据时使用。
     */
    inline fun <reified T : Any> subscribeEnvelope(): Flow<EventEnvelope<T>> =
        _broadcastFlow
            .filter { it.payload is T && it.payload !is StickyCleared }
            .map { @Suppress("UNCHECKED_CAST") it as EventEnvelope<T> }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  粘性事件管理
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 清除此 Scope 内指定类型的粘性事件缓存。
     *
     * [Fix-4] 改走 [enqueue]，使清除操作经过完整拦截链（而非直接 emit），
     * LoggingInterceptor 可正常记录此清除操作，拦截器也可对其进行处理。
     *
     * 使用 CRITICAL 优先级确保清除操作优先于其他 Scope 事件执行。
     *
     * @param clazz 要清除粘性缓存的事件类型
     */
    fun <T : Any> clearSticky(clazz: KClass<T>) {
        _coroutineScope.launch {
            enqueue(
                EventEnvelope(
                    payload = StickyCleared(clazz),
                    priority = EventPriority.CRITICAL,
                    mode = DeliveryMode.STICKY,
                    scope = scopeName  // 标记为此 Scope，日志可追踪
                )
            )
        }
    }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  Scope 内拦截器管理
    //  Scope 内的拦截器独立于全局拦截器，不影响也不被影响于全局总线。
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 向此 Scope 添加拦截器（仅影响此 Scope 的事件）。
     * 添加后按 order 升序排序，@Synchronized 保护列表一致性。
     */
    @Synchronized
    fun addInterceptor(interceptor: EventInterceptor) {
        _interceptors.add(interceptor)
        _interceptors.sortBy { it.order }
    }
    
    /** 从此 Scope 移除拦截器（不存在时静默忽略） */
    @Synchronized
    fun removeInterceptor(interceptor: EventInterceptor) {
        _interceptors.remove(interceptor)
    }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  生命周期
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 销毁此 Scope，释放所有相关资源。
     *
     * 销毁后不可再使用（[checkNotDestroyed] 会抛出 IllegalStateException）。
     * 若需重新使用同名 Scope，调用 [FlowEventBus.scope] 重新创建。
     *
     * 销毁步骤：
     * 1. 标记 [_isDestroyed] = true（防止后续 publish 调用）
     * 2. 取消 Scope 协程作用域（[Fix-1/5] runInterruptible 中断 IO 线程）
     * 3. 关闭所有 UNICAST Channel（订阅者的 Flow.collect 正常结束）
     * 4. 清空 Channel 表和 Sticky 流表
     *
     * 注意：[_broadcastFlow] 是 SharedFlow，不需要显式关闭。
     */
    internal fun destroy() {
        _isDestroyed = true
        // CancellationException 使协程以"正常取消"而非"异常失败"的方式结束
        _coroutineScope.cancel(CancellationException("ScopedEventBus[$scopeName] destroyed"))
        _unicastChannels.values.forEach { it.close() }
        _unicastChannels.clear()
        _stickyFlows.clear()
    }
    
    /** 此 Scope 是否已被销毁 */
    val isDestroyed: Boolean get() = _isDestroyed
    
    // ══════════════════════════════════════════════════════════════════════════
    //  内部工具
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 构建带有 Scope 标记的 [EventEnvelope]。
     * scope 字段自动设置为 [scopeName]，用于日志中区分全局事件和 Scope 事件。
     */
    private fun <T : Any> buildEnvelope(
        event: T,
        priority: EventPriority,
        mode: DeliveryMode,
        tag: String?
    ) = EventEnvelope(event, priority, mode, scope = scopeName, tag = tag)
    
    /**
     * Scope 内事件入队（Scope 本地的 enqueue，仅使用 Scope 内拦截器链）。
     *
     * 注意：若 Scope 内无拦截器（典型情况），直接 offer 到队列，跳过链构建开销。
     * 若 Scope 内有拦截器，流程与全局 enqueue 完全对称。
     *
     * [Fix-4] clearSticky 现在也走此 enqueue，日志可正常记录清除操作。
     */
    private suspend fun enqueue(envelope: EventEnvelope<*>) {
        val snapshot = synchronized(this) { _interceptors.toList() }
        val processed = if (snapshot.isEmpty()) envelope  // 无拦截器时的快捷路径
        else {
            val chain = RealInterceptorChain(envelope, snapshot)
            chain.proceed(envelope)
        }
        if (processed == null) {
            logger.onCancelled(envelope, "cancelled by scope[$scopeName] interceptor")
            return
        }
        _priorityQueue.offer(processed)
    }
    
    /**
     * 获取或创建指定类型对应的粘性 SharedFlow（[Fix-3] 的 Scope 内实现）。
     *
     * @PublishedApi 允许 inline 函数（subscribeSticky）访问此 internal 方法
     */
    @PublishedApi
    internal fun getOrCreateStickyFlow(clazz: KClass<*>): MutableSharedFlow<EventEnvelope<*>> =
        _stickyFlows.computeIfAbsent(clazz) {
            MutableSharedFlow(
                replay = 1,
                extraBufferCapacity = 128,
                onBufferOverflow = BufferOverflow.DROP_OLDEST
            )
        }
    
    /**
     * 检查 Scope 是否已被销毁，防止在销毁后调用 publish 等方法。
     * 由所有 publish 变体在执行首行调用。
     */
    private fun checkNotDestroyed() {
        check(!_isDestroyed) {
            "ScopedEventBus[$scopeName] has already been destroyed. " +
                    "Call FlowEventBus.scope(\"$scopeName\") to create a new one."
        }
    }
    
    override fun toString(): String =
        "ScopedEventBus(name=$scopeName, destroyed=$_isDestroyed)"
}