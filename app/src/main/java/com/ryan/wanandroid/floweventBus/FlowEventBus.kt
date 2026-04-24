package com.ryan.wanandroid.floweventBus

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.PriorityBlockingQueue
import kotlin.reflect.KClass

// ══════════════════════════════════════════════════════════════════════════════
//  FlowEventBus.kt — 增强版 Kotlin Flow 全局事件总线
//
//  ┌─────────────────────────────────────────────────────────────────────┐
//  │                         整体架构                                    │
//  │                                                                     │
//  │  publish*(event, priority, tag)                                     │
//  │          │                                                          │
//  │          ▼                                                          │
//  │  ┌───────────────────────┐                                          │
//  │  │    InterceptorChain   │  ← 拦截 / 修改 / 取消 / 日志            │
//  │  └──────────┬────────────┘                                          │
//  │             │ 通过拦截，进入优先级队列                               │
//  │             ▼                                                       │
//  │  ┌───────────────────────────────────────┐                         │
//  │  │       PriorityBlockingQueue           │  ← 线程安全优先级队列   │
//  │  │    CRITICAL(20) > HIGH(10) >           │                        │
//  │  │    NORMAL(5)   > LOW(0)                │                        │
//  │  └──────────────┬────────────────────────┘                         │
//  │                 │ 调度协程不断取出最高优先级事件                     │
//  │                 ▼                                                   │
//  │  ┌──────────────────────────────────────────────────┐              │
//  │  │              dispatchEnvelope()                  │              │
//  │  └──────┬────────────────┬───────────────┬──────────┘              │
//  │         │ BROADCAST      │ STICKY        │ UNICAST                 │
//  │         ▼                ▼               ▼                         │
//  │    SharedFlow       SharedFlow        Channel                      │
//  │    (replay=0)       (replay=1)      (per-type)                     │
//  │    多播给所有        多播+新订阅者    FIFO竞争                       │
//  │    活跃订阅者        收到最新事件     单一消费者                     │
//  │         │                │               │                         │
//  │         └────────────────┴───────────────┘                         │
//  │                          │                                         │
//  │                   subscribe*()                                     │
//  │                          │                                         │
//  │         ┌────────────────┴──────────────────┐                      │
//  │         │ LifecycleOwner                    │ CoroutineScope       │
//  │         │ observeEvent<T> { }               │ collectEvent<T> { }  │
//  │         └───────────────────────────────────┘                      │
//  └─────────────────────────────────────────────────────────────────────┘
//
//  核心特性一览：
//  ① Multicast    广播：SharedFlow(replay=0)，全部活跃订阅者收到
//  ② Sticky       粘性：SharedFlow(replay=1)，迟到订阅者收最新事件
//  ③ Unicast      单播：Channel FIFO，仅一个订阅者消费（指令型事件）
//  ④ Priority     优先级：CRITICAL>HIGH>NORMAL>LOW，高优先先调度
//  ⑤ Interceptor  拦截链：责任链，可改/取消/日志/限流/去重
//  ⑥ Logger       日志：全生命周期追踪，可查询/统计
//  ⑦ Scope        作用域隔离：命名 Scope，事件互不干扰
// ══════════════════════════════════════════════════════════════════════════════

object FlowEventBus {

    // ══════════════════════════════════════════════════════════════════════════
    //  底层传输：全局流与通道
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 全局广播流（Multicast）
     *
     * · replay = 0       → 仅当前活跃订阅者收到；订阅前的事件不会重放
     * · extraBuffer = 256 → 缓冲区，避免高并发时发布侧协程挂起
     * · DROP_OLDEST      → 缓冲满时丢弃最旧的事件（可换 SUSPEND 让发布者等待）
     */
    @PublishedApi
    internal val _broadcastFlow = MutableSharedFlow<EventEnvelope<*>>(
        
        replay = 0,
        extraBufferCapacity = 256,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /**
     * 全局粘性广播流（Sticky Multicast）
     *
     * · replay = 1       → 新订阅者立即收到最近一条同类型事件（"粘性"的核心）
     *   注意：replay 是对**所有**类型共用的，因此新订阅者收到的是最近一条任意类型
     *   的粘性事件；业务层通过 filterIsInstance 只保留自己关心的类型即可。
     */
    @PublishedApi
    internal val _stickyFlow = MutableSharedFlow<EventEnvelope<*>>(
        replay = 1,
        extraBufferCapacity = 256,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /**
     * 全局单播通道表（Unicast）
     *
     * · key   = 事件类的 KClass（类型即通道 ID）
     * · value = Channel<EventEnvelope<*>>（容量 128，FIFO）
     *
     * Channel 的 `receiveAsFlow()` 在多个订阅者竞争时保证**每条消息只有一个**
     * 协程能 receive 成功，天然实现单播语义。
     */
    @PublishedApi
    internal val _unicastChannels = ConcurrentHashMap<KClass<*>, Channel<EventEnvelope<*>>>()

    // ══════════════════════════════════════════════════════════════════════════
    //  优先级调度器
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 优先级阻塞队列（线程安全）
     *
     * [EventEnvelope] 实现了 [Comparable]（按 priority.level 降序）。
     * [PriorityBlockingQueue.take] 每次返回**当前最高优先级**的事件。
     *
     * 例：队列中有 [LOW, CRITICAL, NORMAL] 三条事件时：
     * 第1次 take() → CRITICAL（level=20）
     * 第2次 take() → NORMAL（level=5）
     * 第3次 take() → LOW（level=0）
     */
    private val _priorityQueue = PriorityBlockingQueue<EventEnvelope<*>>()

    /**
     * 调度协程作用域
     *
     * · SupervisorJob → 子协程异常不向上传播，调度器本身保持存活
     * · CoroutineName → 便于在调试工具中识别协程
     */
    private val _dispatcherScope = CoroutineScope(
        SupervisorJob() +
            Dispatchers.Default +
            CoroutineName("FlowEventBus-Dispatcher")
    )

    // ══════════════════════════════════════════════════════════════════════════
    //  拦截链 & 日志
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 全局拦截器列表（按 order 升序排列，order 小的先执行）
     * 使用 @Synchronized 保护写操作；读操作（取快照）通过 synchronized 块完成。
     */
    private val _interceptors = mutableListOf<EventInterceptor>()

    /**
     * 全局事件日志追踪器（公开只读）
     *
     * 使用示例：
     * ```kotlin
     * FlowEventBus.logger.snapshot()               // 所有日志
     * FlowEventBus.logger.filterByType(LoginEvent::class) // 按类型
     * FlowEventBus.logger.stats()                  // 统计摘要
     * ```
     */
    val logger = EventLogger()

    // ══════════════════════════════════════════════════════════════════════════
    //  命名作用域注册表
    // ══════════════════════════════════════════════════════════════════════════

    /** key = scope 名称，value = ScopedEventBus 实例 */
    private val _scopes = ConcurrentHashMap<String, ScopedEventBus>()

    // ══════════════════════════════════════════════════════════════════════════
    //  初始化
    // ══════════════════════════════════════════════════════════════════════════

    init {
        // 注册内置日志拦截器（order = MIN_VALUE，确保最先执行，记录事件原始状态）
        addInterceptor(LoggingInterceptor(logger = logger))
        // 启动优先级调度协程（常驻后台，持续从队列取事件并分发）
        startPriorityDispatcher()
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  优先级调度协程（私有）
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 启动优先级调度循环
     *
     * 调度协程运行在 [Dispatchers.IO]（可阻塞线程池），因为
     * [PriorityBlockingQueue.take] 是 **阻塞调用**——队列空时线程挂起等待，
     * 直到有新事件入队。使用 IO 线程池避免阻塞 Default（CPU）线程池。
     *
     * 流程：
     * 1. take() 阻塞等待 → 拿到最高优先级的 EventEnvelope
     * 2. 切换到 Default 线程池执行 dispatchEnvelope()（非阻塞协程分发）
     * 3. 回到 IO 线程继续等待下一条
     */
    private fun startPriorityDispatcher() {
        _dispatcherScope.launch(Dispatchers.IO) {
            while (isActive) {
                // ① 阻塞等待：队列空时挂起 IO 线程，有事件时唤醒
                val envelope = _priorityQueue.take()
                // ② 切换到 Default 做实际 emit/send（避免在 IO 线程长时间持有锁）
                withContext(Dispatchers.Default) {
                    dispatchEnvelope(envelope)
                }
            }
        }
    }

    /**
     * 根据投递模式将信封分发到对应的流/通道
     */
    private suspend fun dispatchEnvelope(envelope: EventEnvelope<*>) {
        val start = System.currentTimeMillis()
        when (envelope.mode) {
            DeliveryMode.BROADCAST -> {
                _broadcastFlow.emit(envelope)
                logger.onDeliver(
                    envelope,
                    subscriberCount = _broadcastFlow.subscriptionCount.value,
                    elapsedMs = System.currentTimeMillis() - start
                )
            }
            DeliveryMode.STICKY -> {
                _stickyFlow.emit(envelope)
                logger.onDeliver(
                    envelope,
                    subscriberCount = _stickyFlow.subscriptionCount.value,
                    elapsedMs = System.currentTimeMillis() - start
                )
            }
            DeliveryMode.UNICAST -> {
                // 按事件类型找到对应的 Channel；若不存在则创建
                val channel = _unicastChannels.getOrPut(envelope.payload::class) {
                    Channel(capacity = 128)
                }
                channel.send(envelope)
                logger.onDeliver(envelope, subscriberCount = 1,
                    elapsedMs = System.currentTimeMillis() - start)
            }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  拦截器管理 API（公开）
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 注册全局拦截器
     *
     * 注册后自动按 [EventInterceptor.order] 升序排序。
     * 每次发布事件时，拦截器按 order 依次执行。
     *
     * 示例：
     * ```kotlin
     * // 注册去重拦截器（300ms 内同类型事件只通过一次）
     * FlowEventBus.addInterceptor(DeduplicationInterceptor(windowMs = 300))
     *
     * // 注册自定义过滤拦截器
     * FlowEventBus.addInterceptor(FilterInterceptor { envelope ->
     *     envelope.priority != EventPriority.LOW || debugMode
     * })
     * ```
     */
    @Synchronized
    fun addInterceptor(interceptor: EventInterceptor) {
        _interceptors.add(interceptor)
        _interceptors.sortBy { it.order }
    }

    /** 移除全局拦截器 */
    @Synchronized
    fun removeInterceptor(interceptor: EventInterceptor) {
        _interceptors.remove(interceptor)
    }

    /** 获取当前全局拦截器列表的只读快照 */
    fun interceptors(): List<EventInterceptor> =
        synchronized(this) { _interceptors.toList() }

    // ══════════════════════════════════════════════════════════════════════════
    //  核心内部方法：拦截链 → 优先级队列
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 将信封经过拦截链处理后入队
     *
     * 拦截链是同步/挂起的（在发布者的协程上下文中执行）；
     * 真正的分发（emit/send）发生在调度协程中，对发布者透明。
     */
    private suspend fun enqueue(envelope: EventEnvelope<*>) {
        // 取拦截器列表快照（避免拦截链执行期间列表被修改）
        val snapshot = synchronized(this) { _interceptors.toList() }
        val chain = RealInterceptorChain(envelope, snapshot)
        val processed = chain.proceed(envelope)
        // null 表示被拦截器取消，不入队
        if (processed != null) {
            _priorityQueue.offer(processed) // offer 是非阻塞的，立即返回
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  发布 API（全局，无作用域）
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 发布广播事件（Multicast）
     *
     * 所有当前活跃的 [subscribe] 订阅者均会收到此事件。
     * 优先级高的事件在调度队列中优先处理（先到达订阅者）。
     *
     * @param event    业务事件对象（任意类型）
     * @param priority 调度优先级，默认 [EventPriority.NORMAL]
     * @param tag      自定义标签，便于日志过滤（如 "payment", "nav"）
     *
     * 使用示例：
     * ```kotlin
     * // 普通发布
     * FlowEventBus.publish(UserLoginEvent("alice", "token123"))
     *
     * // 高优先级发布
     * FlowEventBus.publish(NetworkErrorEvent(), priority = EventPriority.CRITICAL)
     *
     * // 带 tag 发布（便于日志过滤）
     * FlowEventBus.publish(CartUpdateEvent(), tag = "cart")
     * ```
     */
    suspend fun <T : Any> publish(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) {
        val envelope = EventEnvelope(
            payload = event,
            priority = priority,
            mode = DeliveryMode.BROADCAST,
            tag = tag
        )
        enqueue(envelope)
    }

    /**
     * 非挂起广播发布（fire-and-forget）
     *
     * 内部启动协程发送，适合在点击回调、Java 代码等不能使用 suspend 的场景。
     * 事件实际发布是异步的，调用方不等待。
     *
     * @param scope 用于启动内部协程的 CoroutineScope（通常传 viewModelScope）
     */
    fun <T : Any> publishSync(
        event: T,
        scope: CoroutineScope,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) {
        scope.launch { publish(event, priority, tag) }
    }

    /**
     * 发布粘性广播事件（Sticky Multicast）
     *
     * 在普通广播基础上，新订阅者（晚于事件发布的订阅者）也能立即收到
     * 该类型最近一条粘性事件。
     *
     * 适合："当前用户信息"、"全局配置"、"深色模式"等状态型数据。
     *
     * 使用示例：
     * ```kotlin
     * FlowEventBus.publishSticky(ConfigChangedEvent(darkMode = true))
     * // 之后任何时候订阅 ConfigChangedEvent，立即收到最新配置
     * ```
     */
    suspend fun <T : Any> publishSticky(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) {
        val envelope = EventEnvelope(
            payload = event,
            priority = priority,
            mode = DeliveryMode.STICKY,
            tag = tag
        )
        enqueue(envelope)
    }

    /**
     * 发布单播事件（Unicast / One-Shot）
     *
     * 仅有**一个**订阅者能收到此事件（FIFO 竞争消费）。
     * 适合：页面导航指令、一次性 Toast、支付回调等"只处理一次"的场景。
     *
     * 使用示例：
     * ```kotlin
     * FlowEventBus.publishOnce(NavigateToDetailEvent(itemId = 42L))
     * // 多个 Fragment 同时订阅，只有一个会收到此导航指令
     * ```
     */
    suspend fun <T : Any> publishOnce(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) {
        val envelope = EventEnvelope(
            payload = event,
            priority = priority,
            mode = DeliveryMode.UNICAST,
            tag = tag
        )
        enqueue(envelope)
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  订阅 API（全局，无作用域）
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 订阅广播事件（Multicast）
     *
     * 返回 [Flow<T>]，配合 [lifecycleScope] 或 [viewModelScope] 收集。
     * 通常不直接调用，而是使用扩展函数 [observeEvent] / [collectEvent]。
     *
     * 使用示例：
     * ```kotlin
     * // 在 ViewModel 中
     * viewModelScope.launch {
     *     FlowEventBus.subscribe<UserLoginEvent>()
     *         .collect { event -> handleLogin(event) }
     * }
     * ```
     */
    inline fun <reified T : Any> subscribe(): Flow<T> =
        _broadcastFlow
            .filter { it.payload is T }                         // 过滤类型（处理类型擦除）
            .map { @Suppress("UNCHECKED_CAST") it.payload as T } // 解包信封，返回业务事件

    /**
     * 订阅粘性广播事件
     *
     * 新订阅者立即收到该类型最近一条粘性事件，之后持续接收新发布的同类粘性事件。
     * 哨兵事件 [StickyCleared] 自动过滤，业务层无感知。
     */
    inline fun <reified T : Any> subscribeSticky(): Flow<T> =
        _stickyFlow
            .filter { it.payload is T && it.payload !is StickyCleared } // 过滤类型 + 哨兵
            .map { @Suppress("UNCHECKED_CAST") it.payload as T }

    /**
     * 订阅单播事件（竞争消费）
     *
     * 多个协程同时调用 subscribeOnce<T>() 时，每条事件仅有一个协程能 receive。
     * 底层是同一个 Channel 的多个消费者，由 Kotlin Channel 的 FIFO 特性保证。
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
     *
     * 需要访问 priority / tag / id / timestamp / scope 等元数据时使用。
     * 示例：监控模块统计高优先级事件的分发延迟
     *
     * ```kotlin
     * FlowEventBus.subscribeEnvelope<PaymentEvent>()
     *     .collect { envelope ->
     *         analytics.track(envelope.id, envelope.priority, envelope.elapsedMs)
     *     }
     * ```
     */
    inline fun <reified T : Any> subscribeEnvelope(): Flow<EventEnvelope<T>> =
        _broadcastFlow
            .filter { it.payload is T }
            .map { @Suppress("UNCHECKED_CAST") it as EventEnvelope<T> }

    // ══════════════════════════════════════════════════════════════════════════
    //  粘性事件管理
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 清除全局粘性事件缓存（指定类型）
     *
     * 调用后，新的 [subscribeSticky] 订阅者不再收到该类型的旧事件。
     *
     * 实现原理：
     * SharedFlow 的 replay 缓存无法直接清除。本方法向粘性流发布一个
     * [StickyCleared] 哨兵事件覆盖缓存；订阅侧已通过 filter 屏蔽哨兵，
     * 因此对业务层透明。
     *
     * @param clazz 要清除的事件类型（如 `ConfigChangedEvent::class`）
     */
    fun <T : Any> clearSticky(clazz: KClass<T>) {
        _dispatcherScope.launch {
            _stickyFlow.emit(
                EventEnvelope(
                    payload = StickyCleared(clazz),
                    priority = EventPriority.CRITICAL, // CRITICAL 优先入队，尽快覆盖缓存
                    mode = DeliveryMode.STICKY
                )
            )
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  作用域 API
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 获取或创建命名作用域总线
     *
     * 不同 scope 的事件完全隔离：
     * - scope("user") 发布的事件，只有 scope("user").subscribe() 的订阅者能收到
     * - 全局 [subscribe] 不会收到任何 scope 内的事件
     *
     * scope 是懒加载的：首次调用时创建，[destroyScope] 时销毁。
     *
     * 适用场景：
     * - 模块化架构：user / order / payment 各自隔离
     * - 页面级事件：为每个 Activity 创建独立 scope，页面销毁时 destroy
     * - 测试隔离：测试用例各自使用独立 scope，互不干扰
     *
     * 使用示例：
     * ```kotlin
     * // 模块 A：发布到 "payment" scope
     * val paymentBus = FlowEventBus.scope("payment")
     * paymentBus.publish(PaymentSuccessEvent(orderId = "123"))
     *
     * // 模块 B：订阅 "payment" scope
     * FlowEventBus.scope("payment")
     *     .subscribe<PaymentSuccessEvent>()
     *     .collect { handlePayment(it) }
     * ```
     *
     * @param name scope 名称，大小写敏感，建议使用模块名或页面名
     */
    fun scope(name: String): ScopedEventBus =
        _scopes.getOrPut(name) { ScopedEventBus(name, logger) }

    /**
     * 销毁命名作用域，释放所有资源
     *
     * 调用后该 scope 的协程取消、Channel 关闭。
     * 后续调用 [scope] 同名会创建全新实例。
     *
     * @param name 要销毁的 scope 名称
     */
    fun destroyScope(name: String) {
        _scopes.remove(name)?.destroy()
    }

    /** 返回当前所有活跃 scope 名称列表 */
    fun activeScopes(): List<String> = _scopes.keys.toList()

    // ══════════════════════════════════════════════════════════════════════════
    //  全局生命周期
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 关闭整个事件总线（通常在 Application.onTerminate() 中调用）
     *
     * 执行：
     * 1. 取消调度协程
     * 2. 关闭所有 Channel（单播通道）
     * 3. 销毁所有命名 scope
     */
    fun shutdown() {
        _dispatcherScope.cancel(CancellationException("FlowEventBus shutdown"))
        _unicastChannels.values.forEach { it.close() }
        _unicastChannels.clear()
        _scopes.values.forEach { it.destroy() }
        _scopes.clear()
    }
}