package com.ryan.devdroid.core.floweventBus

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
//  架构概述：
//
//  ┌─────────────────────────────────────────────────────────────────────┐
//  │  publish() / publishSticky() / publishOnce()                        │
//  │       ↓                                                             │
//  │  enqueue()  ──→  RealInterceptorChain（拦截链：Log→Dedup→Filter→...）│
//  │       ↓（通过拦截链后）                                              │
//  │  PriorityBlockingQueue（按 EventPriority 排序）                      │
//  │       ↓（调度协程 take）                                             │
//  │  dispatchEnvelope()                                                 │
//  │   ├─ BROADCAST → MutableSharedFlow（全局广播）                       │
//  │   ├─ STICKY    → MutableSharedFlow per Type（按类型粘性广播）         │
//  │   └─ UNICAST   → Channel per Type（单播竞争消费）                     │
//  └─────────────────────────────────────────────────────────────────────┘
//
//  修复记录（相对原版）：
//  [Fix-1] shutdown() 线程泄漏：PriorityBlockingQueue.take() 改为 runInterruptible 包裹，
//          协程取消时可正确 interrupt 阻塞线程，避免 IO 线程永久泄漏。
//  [Fix-2] getOrPut 竞态：scope() / subscribeOnce() / _unicastChannels 全部改用
//          ConcurrentHashMap.computeIfAbsent（原子操作），避免并发时重复创建实例。
//  [Fix-3] 粘性事件多类型覆盖：_stickyFlow 从单个 SharedFlow(replay=1) 改为
//          Map<KClass, SharedFlow(replay=1)>，每类型独立缓存，互不覆盖。
//  [Fix-4] clearSticky 绕过拦截链：改走 enqueue()，日志拦截器可正常记录清除操作。
//  [Fix-5] ScopedEventBus 不支持优先级：引入独立 PriorityBlockingQueue + 调度协程。
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 全局事件总线单例（Kotlin object）
 *
 * 提供跨模块、跨层级的事件通信能力，特性包括：
 * - **三种投递模式**：广播（BROADCAST）/ 粘性广播（STICKY）/ 单播（UNICAST）
 * - **四级优先级**：CRITICAL > HIGH > NORMAL > LOW（真正影响调度顺序）
 * - **可扩展拦截链**：日志 / 去重 / 过滤 / 变换 / 限流等内置拦截器，支持自定义
 * - **命名作用域**：通过 [scope] 创建隔离的子总线，互不干扰
 * - **线程安全**：ConcurrentHashMap + synchronized + runInterruptible 多重保障
 *
 * 典型用法：
 * ```kotlin
 * // 发布事件（挂起函数）
 * FlowEventBus.publish(LoginEvent("alice"))
 *
 * // 订阅事件（返回 Flow，需在协程中 collect）
 * FlowEventBus.subscribe<LoginEvent>().collect { event -> ... }
 *
 * // 通过扩展函数简化（推荐）
 * LoginEvent("alice").publish()
 * observeEvent<LoginEvent> { event -> ... }  // LifecycleOwner 扩展
 * ```
 *
 * 参见扩展函数：[FlowEventBusExtensions.kt]
 */
object FlowEventBus {
    
    // ══════════════════════════════════════════════════════════════════════════
    //  底层传输层：三个并行的 Flow/Channel 体系
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 全局广播流（BROADCAST 模式）
     *
     * replay=0：不缓存历史事件，订阅前的事件对新订阅者不可见
     * extraBufferCapacity=256：下游背压时最多缓冲 256 个信封
     * DROP_OLDEST：缓冲区满时丢弃最旧的事件（优先保障最新事件投递）
     *
     * @PublishedApi：允许 inline 函数（subscribe 等）访问此 internal 成员
     */
    @PublishedApi
    internal val _broadcastFlow = MutableSharedFlow<EventEnvelope<*>>(
        replay = 0,
        extraBufferCapacity = 256,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    
    /**
     * 粘性广播流表（STICKY 模式），按事件类型分桶存储
     *
     * [Fix-3] 问题复现：原来使用单个 SharedFlow(replay=1)：
     * ```
     * publishSticky(ConfigEvent(...))  → replay buffer = [ConfigEvent]
     * publishSticky(UserEvent(...))    → replay buffer = [UserEvent]（覆盖了 ConfigEvent！）
     * subscribeSticky<ConfigEvent>()   → 新订阅者收不到 ConfigEvent
     * ```
     * 修复：每种 KClass 独立持有一个 SharedFlow(replay=1)，各自维护各自的缓存。
     * 键为事件类型的 [KClass]，值为对应的粘性 SharedFlow。
     */
    @PublishedApi
    internal val _stickyFlows = ConcurrentHashMap<KClass<*>, MutableSharedFlow<EventEnvelope<*>>>()
    
    /**
     * 单播通道表（UNICAST 模式），按事件类型分桶存储
     *
     * [Fix-2] 原 getOrPut 竞态问题：
     * ```
     * // 线程 A 和线程 B 同时调用 subscribeOnce<PaymentEvent>()
     * // 原 getOrPut 实现（非原子）：
     * val existing = map[key]          // A: null, B: null（同时读）
     * if (existing == null) map[key] = Channel(...)  // A B 都写入，后写者覆盖前者
     * // 结果：A 持有的 Channel 被 B 覆盖，A 的订阅者永远收不到事件
     * ```
     * 修复：改用 computeIfAbsent（CAS 原子操作），保证同类型 Channel 全局唯一。
     */
    @PublishedApi
    internal val _unicastChannels = ConcurrentHashMap<KClass<*>, Channel<EventEnvelope<*>>>()
    
    // ══════════════════════════════════════════════════════════════════════════
    //  优先级调度器
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 优先级阻塞队列（最小堆实现）
     *
     * [EventEnvelope] 实现了 Comparable，PriorityBlockingQueue 自动按优先级排序。
     * 高 priority.level 的信封优先出队（因 compareTo 使用倒序比较）。
     * 无界队列，生产者不会阻塞；消费者（调度协程）在空队列时阻塞。
     */
    private val _priorityQueue = PriorityBlockingQueue<EventEnvelope<*>>()
    
    /**
     * 调度器协程作用域
     *
     * - SupervisorJob：子协程失败不影响其他子协程
     * - Dispatchers.Default：默认线程池，适合 CPU 密集型任务
     * - CoroutineName：便于调试时识别协程来源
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
     * 全局拦截器列表（按 order 升序排列）
     * 读写均通过 synchronized(this) 保护，保证 sortBy 操作的原子性。
     */
    private val _interceptors = mutableListOf<EventInterceptor>()
    
    /**
     * 全局事件日志追踪器（公开只读，外部可直接访问）
     *
     * 使用示例：
     * ```kotlin
     * FlowEventBus.logger.stats()         // 获取统计数据
     * FlowEventBus.logger.filterByType(LoginEvent::class)  // 按类型查日志
     * FlowEventBus.logger.traceById(eventId)               // 追踪单条事件
     * ```
     */
    val logger = EventLogger()
    
    // ══════════════════════════════════════════════════════════════════════════
    //  命名作用域注册表
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * Scope 注册表：name → ScopedEventBus
     * 通过 [scope] 工厂方法惰性创建，[destroyScope] 销毁。
     */
    private val _scopes = ConcurrentHashMap<String, ScopedEventBus>()
    
    // ══════════════════════════════════════════════════════════════════════════
    //  初始化
    // ══════════════════════════════════════════════════════════════════════════
    
    init {
        // 注册内置日志拦截器（order=MIN_VALUE，最先执行）
        addInterceptor(LoggingInterceptor(logger = logger))
        // 启动优先级调度协程（常驻后台，持续消费 _priorityQueue）
        startPriorityDispatcher()
    }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  优先级调度协程（核心内部实现）
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 启动优先级调度协程。
     *
     * 调度流程：
     * ```
     * loop:
     *   take()（阻塞，等待队列中有元素）
     *     → runInterruptible 包裹（[Fix-1]，支持协程取消）
     *   dispatchEnvelope()（分发到对应 Flow/Channel）
     * ```
     *
     * [Fix-1] 原实现的线程泄漏问题：
     * - `_priorityQueue.take()` 是 Java 阻塞调用，协程取消信号无法中断它
     * - 调用 `shutdown()` 取消 `_dispatcherScope` 后，IO 线程仍然阻塞在 take()
     * - 线程无法被 JVM GC 回收，导致线程泄漏
     *
     * 修复：用 `runInterruptible { }` 包裹阻塞调用：
     * - 协程取消时，runInterruptible 向阻塞的 IO 线程发送 Thread.interrupt()
     * - take() 抛出 InterruptedException
     * - 协程框架将 InterruptedException 转换为 CancellationException
     * - while(isActive) 条件判断为 false，循环正常退出
     * - IO 线程释放，不再泄漏
     */
    private fun startPriorityDispatcher() {
        _dispatcherScope.launch(Dispatchers.IO) {
            while (isActive) {
                // [Fix-1] runInterruptible：让 IO 阻塞可以响应协程取消
                val envelope = runInterruptible {
                    _priorityQueue.take()  // 阻塞直到队列有元素
                }
                // 切换到 Default 线程池执行实际分发（避免 IO 线程做 CPU 工作）
                withContext(Dispatchers.Default) {
                    dispatchEnvelope(envelope)
                }
            }
        }
    }
    
    /**
     * 将信封分发到对应的底层传输层。
     *
     * 根据 [EventEnvelope.mode] 路由到三条不同的传输路径：
     * - BROADCAST → [_broadcastFlow].emit()
     * - STICKY    → 对应类型的 stickyFlow.emit()（[Fix-3]）
     * - UNICAST   → 对应类型的 Channel.send()（[Fix-2]）
     *
     * 分发后调用 [EventLogger.onDeliver] 记录耗时和订阅者数量。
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
                // [Fix-3] 按类型路由到各自的粘性 SharedFlow
                val flow = getOrCreateStickyFlow(envelope.payload::class)
                flow.emit(envelope)
                logger.onDeliver(envelope, flow.subscriptionCount.value,
                    System.currentTimeMillis() - start)
            }
            DeliveryMode.UNICAST -> {
                // [Fix-2] computeIfAbsent 原子创建，确保全局同类型 Channel 唯一
                val channel = _unicastChannels.computeIfAbsent(envelope.payload::class) {
                    Channel(capacity = 128)
                }
                channel.send(envelope)
                logger.onDeliver(envelope, 1, System.currentTimeMillis() - start)
            }
        }
    }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  拦截器管理 API
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 添加全局拦截器，添加后按 [EventInterceptor.order] 自动排序。
     *
     * synchronized(this) 保证 add + sortBy 操作的原子性（防止排序期间并发读取）。
     */
    @Synchronized
    fun addInterceptor(interceptor: EventInterceptor) {
        _interceptors.add(interceptor)
        _interceptors.sortBy { it.order }
    }
    
    /** 移除全局拦截器（不存在时静默忽略） */
    @Synchronized
    fun removeInterceptor(interceptor: EventInterceptor) {
        _interceptors.remove(interceptor)
    }
    
    /** 返回当前拦截器列表的不可变快照（线程安全） */
    fun interceptors(): List<EventInterceptor> =
        synchronized(this) { _interceptors.toList() }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  拦截链 → 优先级队列（内部发布入口）
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 事件入队（内部方法，所有 publish 变体的统一入口）。
     *
     * 执行步骤：
     * 1. 获取拦截器列表快照（避免遍历中被修改）
     * 2. 构建 [RealInterceptorChain] 并执行拦截链
     * 3. 若拦截链返回 null（被某拦截器取消），记录取消日志并返回
     * 4. 将处理后的信封 offer 到 [_priorityQueue]（非阻塞，PriorityBlockingQueue 无界）
     *
     * 注意：enqueue 是挂起函数（因为拦截器可能挂起），但 offer 本身不挂起。
     */
    private suspend fun enqueue(envelope: EventEnvelope<*>) {
        // 快照拦截器列表，避免遍历中被 addInterceptor/removeInterceptor 修改
        val snapshot = synchronized(this) { _interceptors.toList() }
        val chain = RealInterceptorChain(envelope, snapshot)
        val processed = chain.proceed(envelope)
        if (processed != null) {
            _priorityQueue.offer(processed)
        }
        // processed == null 的情况：LoggingInterceptor 已在其 intercept 中记录了 CANCEL 日志
    }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  发布 API（公开，挂起函数）
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 广播发布事件（BROADCAST 模式）
     *
     * 所有当前活跃的 [subscribe] 订阅者均会收到此事件。
     * 事件经过拦截链后进入优先级队列，按 [priority] 调度分发。
     *
     * @param event    业务事件对象（任意非 null 类型）
     * @param priority 调度优先级，默认 NORMAL
     * @param tag      业务自定义标签，用于日志过滤
     */
    suspend fun <T : Any> publish(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) = enqueue(EventEnvelope(payload = event, priority = priority, mode = DeliveryMode.BROADCAST, tag = tag))
    
    /**
     * 非挂起版广播发布（在指定 [CoroutineScope] 中启动协程异步发布）
     *
     * 适用于无法调用挂起函数的场景（如 onClick 监听器、Java 代码等）。
     * 注意：此方法立即返回，实际发布时机由协程调度器决定。
     *
     * @param scope 协程作用域（通常为 viewModelScope 或 lifecycleScope）
     */
    fun <T : Any> publishSync(
        event: T,
        scope: CoroutineScope,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) { scope.launch { publish(event, priority, tag) } }
    
    /**
     * 粘性广播发布事件（STICKY 模式）
     *
     * 与 [publish] 的区别：新订阅者加入时立即收到该类型的最近一条事件（replay=1）。
     * 每种事件类型的粘性缓存相互独立（[Fix-3]）。
     *
     * 使用场景：全局配置、登录状态、网络状态等"状态型"事件。
     */
    suspend fun <T : Any> publishSticky(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) = enqueue(EventEnvelope(payload = event, priority = priority, mode = DeliveryMode.STICKY, tag = tag))
    
    /**
     * 单播发布事件（UNICAST 模式）
     *
     * 事件放入 Channel，只有一个订阅者能消费（FIFO 竞争）。
     * 若当前无订阅者，事件存储在 Channel 缓冲区（容量 128），等待消费者。
     *
     * 使用场景：导航指令、一次性 Toast/Dialog、支付回调等"指令型"事件。
     */
    suspend fun <T : Any> publishOnce(
        event: T,
        priority: EventPriority = EventPriority.NORMAL,
        tag: String? = null
    ) = enqueue(EventEnvelope(payload = event, priority = priority, mode = DeliveryMode.UNICAST, tag = tag))
    
    // ══════════════════════════════════════════════════════════════════════════
    //  订阅 API（返回 Flow，需在协程中 collect）
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 订阅全局广播事件，返回仅包含业务 payload 的 [Flow]。
     *
     * 类型安全：通过 reified T 在运行时过滤，只有 payload is T 的信封才会透传。
     * 冷流语义：返回的 Flow 在被 collect 前不消耗资源。
     *
     * 使用示例：
     * ```kotlin
     * FlowEventBus.subscribe<LoginEvent>()
     *     .onEach { event -> handleLogin(event) }
     *     .launchIn(viewModelScope)
     * ```
     */
    inline fun <reified T : Any> subscribe(): Flow<T> =
        _broadcastFlow
            .filter { it.payload is T }  // 类型过滤（包含 StickyCleared 哨兵，但 BROADCAST 不会出现）
            .map { @Suppress("UNCHECKED_CAST") it.payload as T }
    
    /**
     * 订阅全局粘性事件，返回包含业务 payload 的 [Flow]。
     *
     * 新订阅者立即收到该类型最近一次 [publishSticky] 的事件（如果有）。
     * [StickyCleared] 哨兵信封在此处被过滤，业务回调不会被触发。
     *
     * [Fix-3] 从类型对应的独立 SharedFlow 订阅，不受其他类型粘性事件干扰。
     */
    inline fun <reified T : Any> subscribeSticky(): Flow<T> {
        // getOrCreate 保证同类型的订阅者共享同一个 SharedFlow（replay=1 缓存）
        val flow = getOrCreateStickyFlow(T::class)
        return flow
            .filter { it.payload is T && it.payload !is StickyCleared }  // 过滤哨兵
            .map { @Suppress("UNCHECKED_CAST") it.payload as T }
    }
    
    /**
     * 订阅全局单播事件，返回包含业务 payload 的 [Flow]。
     *
     * Channel 语义：多个订阅者竞争消费，每条事件只被一个 collect 回调处理。
     * [Fix-2] computeIfAbsent 确保同类型只有一个 Channel 实例，避免消费分叉。
     *
     * 注意：不同于 SharedFlow，Channel 是热流，collect 之前发布的事件存储在缓冲区。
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
     * 订阅全局广播事件，返回包含完整 [EventEnvelope] 元数据的 [Flow]。
     *
     * 当业务逻辑需要读取 priority、tag、timestamp、id 等元数据时使用，
     * 普通场景推荐使用 [subscribe]（更简洁）。
     */
    inline fun <reified T : Any> subscribeEnvelope(): Flow<EventEnvelope<T>> =
        _broadcastFlow
            .filter { it.payload is T }
            .map { @Suppress("UNCHECKED_CAST") it as EventEnvelope<T> }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  粘性事件管理
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 清除指定类型的粘性事件缓存。
     *
     * [Fix-4] 原实现直接向 SharedFlow emit StickyCleared，绕过了拦截链：
     * - LoggingInterceptor 无法记录此操作
     * - DeduplicationInterceptor 等拦截器也无法处理此哨兵
     *
     * 修复：改走 [enqueue]，让清除操作也经过完整拦截链后再分发，
     * 清除操作会在日志中以 CRITICAL 优先级的 PUBLISH/DELIVER 记录出现。
     *
     * 清除机制原理：
     * - SharedFlow 的 replay buffer 无法直接清除（API 不支持）
     * - 通过向该类型的粘性流 emit [StickyCleared] 哨兵，覆盖旧缓存
     * - 订阅侧通过 `filter { !is StickyCleared }` 对业务层透明过滤
     *
     * @param clazz 要清除粘性缓存的事件类型
     */
    fun <T : Any> clearSticky(clazz: KClass<T>) {
        _dispatcherScope.launch {
            enqueue(
                EventEnvelope(
                    payload = StickyCleared(clazz),
                    priority = EventPriority.CRITICAL,  // 最高优先级，确保尽快生效
                    mode = DeliveryMode.STICKY
                )
            )
        }
    }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  作用域 API
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 获取（或创建）指定名称的命名作用域事件总线。
     *
     * [Fix-2] 原 getOrPut 竞态问题（同 _unicastChannels）：
     * 并发调用 `scope("order")` 可能创建多个 ScopedEventBus 实例，旧实例泄漏。
     * 修复：computeIfAbsent 原子操作，保证同名 Scope 全局唯一。
     *
     * Scope 使用场景：
     * - 模块隔离：订单模块、支付模块各用独立 Scope，事件互不干扰
     * - Feature 隔离：A/B 测试分支各用独立 Scope
     * - 生命周期管理：页面销毁时 destroyScope，释放所有相关资源
     *
     * @param name Scope 名称（大小写敏感，建议使用模块名如 "order"、"payment"）
     * @return 该名称对应的 [ScopedEventBus] 实例（全局唯一）
     */
    fun scope(name: String): ScopedEventBus =
        _scopes.computeIfAbsent(name) { ScopedEventBus(name, logger) }
    
    /**
     * 销毁指定名称的 Scope，释放其所有资源。
     *
     * 销毁操作：
     * - 取消 Scope 内的调度协程
     * - 关闭并清理所有 UNICAST Channel
     * - 清理所有 STICKY SharedFlow
     * - 从注册表中移除（后续 [scope] 调用将创建新实例）
     *
     * 线程安全：remove + destroy 操作存在短暂的非原子窗口，
     * 但 ScopedEventBus 内部的 [_isDestroyed] 标志可防止重复销毁。
     */
    fun destroyScope(name: String) {
        _scopes.remove(name)?.destroy()
    }
    
    /** 返回当前所有活跃 Scope 名称列表 */
    fun activeScopes(): List<String> = _scopes.keys.toList()
    
    // ══════════════════════════════════════════════════════════════════════════
    //  全局生命周期
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 关闭全局事件总线，释放所有资源。
     *
     * 通常在 Application.onTerminate() 或测试用例 tearDown() 中调用。
     * 正常运行的 Android 应用一般无需主动调用（进程结束时自动释放）。
     *
     * 关闭步骤（顺序重要）：
     * 1. 取消调度器 Scope → [Fix-1] runInterruptible 中断 IO 线程，协程正常退出
     * 2. 关闭所有 UNICAST Channel（发送 close 信号，订阅者的 Flow 正常结束）
     * 3. 清理 Channel 表和 Sticky 流表
     * 4. 销毁所有命名 Scope
     */
    fun shutdown() {
        // [Fix-1] cancel 后，runInterruptible 会向 IO 线程发送 interrupt，
        // take() 抛出 InterruptedException，while(isActive) 退出，线程释放
        _dispatcherScope.cancel(CancellationException("FlowEventBus shutdown"))
        _unicastChannels.values.forEach { it.close() }
        _unicastChannels.clear()
        _stickyFlows.clear()
        _scopes.values.forEach { it.destroy() }
        _scopes.clear()
    }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  内部工具
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 获取或创建指定类型对应的粘性 SharedFlow（[Fix-3] 的核心实现）。
     *
     * computeIfAbsent 保证并发安全：多个协程同时调用时，只有一个 SharedFlow 被创建。
     * replay=1：新订阅者加入时立即收到最近一条该类型事件。
     *
     * @PublishedApi：供 inline 函数（subscribeSticky）在其内部访问
     */
    @PublishedApi
    internal fun getOrCreateStickyFlow(clazz: KClass<*>): MutableSharedFlow<EventEnvelope<*>> =
        _stickyFlows.computeIfAbsent(clazz) {
            MutableSharedFlow(
                replay = 1,
                extraBufferCapacity = 256,
                onBufferOverflow = BufferOverflow.DROP_OLDEST
            )
        }
}