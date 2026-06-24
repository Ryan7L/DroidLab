package com.ryan.devdroid.core.floweventBus

import java.util.concurrent.ConcurrentHashMap

// ══════════════════════════════════════════════════════════════════════════════
//  EventInterceptor.kt — 事件拦截链
//
//  修复记录（相对原版）：
//  [Fix-7] DeduplicationInterceptor.lastPassTimestamps 无清理机制：
//          新增基于 TTL 的惰性清理，每次拦截时顺带清除过期条目，避免无限增长。
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 事件拦截器接口（责任链模式 / OkHttp Interceptor 风格）
 *
 * 职责：在事件从 `publish` 到 `dispatch` 的过程中，允许中间件对事件进行：
 * - **过滤**：返回 null 中止事件传递（[FilterInterceptor]）
 * - **变换**：修改/替换 envelope 后继续传递（[TransformInterceptor]）
 * - **监控**：记录日志/统计后透传（[LoggingInterceptor]）
 * - **限流**：按规则限制事件通过频率（[RateLimitInterceptor]、[DeduplicationInterceptor]）
 *
 * 实现注意事项：
 * 1. 必须调用 `chain.proceed(envelope)` 才能将事件传递给下一个拦截器
 * 2. 返回 null 表示拦截并丢弃该事件，后续拦截器不再执行
 * 3. 拦截器按 [order] 升序排列，order 越小越先执行（越靠近发布侧）
 */
interface EventInterceptor {
    /**
     * 拦截器执行顺序（升序）
     *
     * 内置拦截器的 order 分配：
     * - [LoggingInterceptor]       : Int.MIN_VALUE（最先执行，记录原始 publish）
     * - [DeduplicationInterceptor] : 10
     * - [FilterInterceptor]        : 20
     * - [TransformInterceptor]     : 30
     * - [RateLimitInterceptor]     : 40
     *
     * 自定义拦截器建议选择 50+ 的值，避免与内置拦截器冲突。
     */
    val order: Int get() = 0
    
    /**
     * 拦截方法，核心扩展点。
     *
     * @param envelope 当前被处理的事件信封（可能是前一个拦截器变换后的新对象）
     * @param chain    拦截链句柄，调用 [InterceptorChain.proceed] 继续传递
     * @return         处理后的信封（可与入参不同）；返回 null 表示丢弃该事件
     */
    suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>?
}

// ──────────────────────────────────────────────────────────────────────────────

/**
 * 拦截链接口，代表"从当前拦截器之后继续执行"的能力。
 *
 * 每个 [EventInterceptor.intercept] 都会收到一个 [InterceptorChain] 实例，
 * 必须调用 [proceed] 才能让事件继续向下传递。
 */
interface InterceptorChain {
    /** 当前正在处理的事件信封（进入本拦截器时的状态） */
    val envelope: EventEnvelope<*>
    
    /**
     * 将事件传递给链中下一个拦截器（或最终分发给 Flow/Channel）。
     *
     * @param envelope 传入下一个拦截器的信封（通常是当前 envelope 或其变换版本）
     * @return 整条链执行完毕后的最终信封；中途有拦截器返回 null 则为 null
     */
    suspend fun proceed(envelope: EventEnvelope<*>): EventEnvelope<*>?
}

/**
 * 拦截链的标准实现（递归委托风格，参考 OkHttp RealInterceptorChain）
 *
 * 工作原理：
 * - 每次调用 [proceed] 时，创建 index+1 的新链对象并调用下一个拦截器
 * - 当 index >= interceptors.size 时，说明所有拦截器已执行完毕，返回最终信封
 * - 任一拦截器返回 null，向上传播，后续拦截器不再执行
 *
 * @param envelope     当前处理的信封
 * @param interceptors 排序后的拦截器列表（外部保证按 order 升序）
 * @param index        当前执行到列表中的哪个位置（初始为 0）
 */
internal class RealInterceptorChain(
    override val envelope: EventEnvelope<*>,
    private val interceptors: List<EventInterceptor>,
    private val index: Int = 0
) : InterceptorChain {
    
    override suspend fun proceed(envelope: EventEnvelope<*>): EventEnvelope<*>? {
        // 所有拦截器执行完毕，返回最终信封，由调度器放入 PriorityBlockingQueue
        if (index >= interceptors.size) return envelope
        // 构造下一层链对象（index+1），将控制权交给下一个拦截器
        val nextChain = RealInterceptorChain(envelope, interceptors, index + 1)
        return interceptors[index].intercept(envelope, nextChain)
    }
}

// ══════════════════════════════════════════════════════════════════════════════
//  内置拦截器
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 日志拦截器（LoggingInterceptor）
 *
 * 职责：在事件生命周期的关键节点记录日志，不对事件做任何修改。
 *
 * 执行时机（order = Int.MIN_VALUE，最先执行）：
 * - 进入拦截链时调用 [EventLogger.onPublish]，记录 PUBLISH 日志
 * - 整条链返回后，若结果为 null 则调用 [EventLogger.onCancelled]，记录 CANCEL 日志
 *
 * 注意：DELIVER 日志由调度器（dispatchEnvelope）在实际 emit/send 后记录，
 * 不在此拦截器中记录，以便获取准确的订阅者数量和耗时数据。
 *
 * @param order  执行顺序，默认 [Int.MIN_VALUE] 确保最先执行（记录原始事件而非变换后的）
 * @param logger 全局事件日志追踪器实例
 */
class LoggingInterceptor(
    override val order: Int = Int.MIN_VALUE,
    private val logger: EventLogger
) : EventInterceptor {
    
    override suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>? {
        // 记录事件进入拦截链（PUBLISH）
        logger.onPublish(envelope)
        val result = chain.proceed(envelope)
        // 若整条链返回 null，记录取消原因
        if (result == null) {
            logger.onCancelled(envelope, reason = "cancelled by interceptor chain")
        }
        return result
    }
}

/**
 * 去重拦截器（DeduplicationInterceptor）
 *
 * 职责：在指定时间窗口内，丢弃同类型重复事件，防止高频重复触发（如按钮连点、
 * 传感器抖动、网络重试等场景）。
 *
 * 去重粒度（默认）：同一 Scope + 同一事件类型，视为"同一类事件"。
 * 可通过重写 [getDedupeKey] 自定义去重粒度（如精确到 payload 内容字段）。
 *
 * [Fix-7] 原来 lastPassTimestamps 只增不减问题：
 * - 原实现：Map 只在 intercept 时新增/更新条目，从不删除，随事件类型数量线性增长。
 * - 修复：新增基于 TTL 的**惰性清理**机制——每次进入 intercept 时，
 *   扫描并移除超过 [cleanupThresholdMs] 的过期条目。
 * - 惰性策略不引入额外定时器/线程，适合事件类型数量有限的典型 Android 应用。
 *
 * @param order              执行顺序，默认 10
 * @param windowMs           去重时间窗口（毫秒），窗口内同类型事件只有第一个通过
 * @param cleanupThresholdMs 条目过期阈值（毫秒），超过此时间的记录在下次触发时惰性删除；
 *                           设为 [Long.MAX_VALUE] 可禁用清理（不推荐，内存泄漏风险）
 */
open class DeduplicationInterceptor(
    override val order: Int = 10,
    private val windowMs: Long = 300L,
    private val cleanupThresholdMs: Long = windowMs * 10
) : EventInterceptor {
    
    /**
     * 存储每个 dedupeKey 最近一次通过的时间戳。
     * 使用 [ConcurrentHashMap] 保证多协程并发写入安全。
     */
    private val lastPassTimestamps = ConcurrentHashMap<String, Long>()
    
    override suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>? {
        val key = getDedupeKey(envelope)
        val now = System.currentTimeMillis()
        
        // 惰性清理：移除所有超过 cleanupThresholdMs 未被触发的过期条目
        cleanupExpired(now)
        
        val lastPass = lastPassTimestamps[key] ?: 0L
        return if (now - lastPass < windowMs) {
            // 在去重窗口内，丢弃此事件
            null
        } else {
            // 超出窗口，更新时间戳并继续传递
            lastPassTimestamps[key] = now
            chain.proceed(envelope)
        }
    }
    
    /**
     * 计算事件的去重 Key。
     *
     * 默认实现：`"${scope}:${eventClass.qualifiedName}"`
     * 例如："order:com.example.PaymentEvent"
     *
     * 可重写此方法实现更细粒度的去重，例如：
     * ```kotlin
     * override fun getDedupeKey(envelope: EventEnvelope<*>): String {
     *     val payload = envelope.payload
     *     return if (payload is SearchEvent) "search:${payload.query}"
     *     else super.getDedupeKey(envelope)
     * }
     * ```
     */
    protected open fun getDedupeKey(envelope: EventEnvelope<*>): String =
        "${envelope.scope ?: "global"}:${envelope.payload::class.qualifiedName}"
    
    /**
     * 惰性 TTL 清理：遍历 Map 并移除超过 [cleanupThresholdMs] 的过期条目。
     *
     * 使用 Iterator.remove() 在遍历中安全删除（ConcurrentHashMap 支持此操作）。
     * 当 [cleanupThresholdMs] 为 [Long.MAX_VALUE] 时跳过清理（禁用模式）。
     */
    private fun cleanupExpired(now: Long) {
        if (cleanupThresholdMs == Long.MAX_VALUE) return
        val iter = lastPassTimestamps.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            if (now - entry.value > cleanupThresholdMs) iter.remove()
        }
    }
}

/**
 * 过滤拦截器（FilterInterceptor）
 *
 * 职责：根据自定义谓词决定事件是否继续传递。
 * 谓词返回 false 时，事件被静默丢弃（不会触发 CANCEL 日志，除非有 LoggingInterceptor）。
 *
 * 使用示例：
 * ```kotlin
 * // 只允许 HIGH 及以上优先级的事件通过
 * FlowEventBus.addInterceptor(FilterInterceptor { envelope ->
 *     envelope.priority.level >= EventPriority.HIGH.level
 * })
 *
 * // 只处理携带特定 tag 的事件
 * FlowEventBus.addInterceptor(FilterInterceptor { it.tag == "payment" })
 * ```
 *
 * @param order     执行顺序，默认 20（在去重之后，变换之前）
 * @param predicate 过滤谓词（挂起函数，支持异步判断），返回 true 则通过
 */
class FilterInterceptor(
    override val order: Int = 20,
    private val predicate: suspend (EventEnvelope<*>) -> Boolean
) : EventInterceptor {
    
    override suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>? =
        // 谓词为 true → 继续；为 false → 返回 null 丢弃
        if (predicate(envelope)) chain.proceed(envelope) else null
}

/**
 * 变换拦截器（TransformInterceptor）
 *
 * 职责：对事件信封进行内容变换（替换 payload、修改 priority/tag 等），
 * 然后将变换后的新信封继续传递给后续拦截器。
 *
 * 使用示例：
 * ```kotlin
 * // 将所有 LOW 优先级事件提升为 NORMAL
 * FlowEventBus.addInterceptor(TransformInterceptor { envelope ->
 *     if (envelope.priority == EventPriority.LOW)
 *         envelope.copy(priority = EventPriority.NORMAL)
 *     else envelope
 * })
 *
 * // 为所有支付事件自动附加 tag
 * FlowEventBus.addInterceptor(TransformInterceptor { envelope ->
 *     if (envelope.payload is PaymentEvent) envelope.copy(tag = "payment")
 *     else envelope
 * })
 * ```
 *
 * @param order     执行顺序，默认 30（在过滤之后）
 * @param transform 变换函数（挂起），接收原信封，返回新信封（不可返回 null）
 */
class TransformInterceptor(
    override val order: Int = 30,
    private val transform: suspend (EventEnvelope<*>) -> EventEnvelope<*>
) : EventInterceptor {
    
    override suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>? = chain.proceed(transform(envelope))
    // 先变换，再传递（下一个拦截器看到的已是变换后的信封）
}

/**
 * 令牌桶限流拦截器（RateLimitInterceptor）
 *
 * 职责：限制每秒最多允许通过的事件数量，超出部分被静默丢弃。
 * 适用于防止事件风暴（如传感器数据、网络包等高频事件淹没消费者）。
 *
 * 实现说明：
 * - 以"秒"为时间窗口，每个新秒重置计数器（滑动窗口近似，非精确令牌桶）
 * - `synchronized(this)` 保证计数器读写的原子性（替代 @Volatile + CAS）
 *
 * 局限性：
 * - 时间窗口边界处可能出现短暂的 2x burst（窗口末尾 + 新窗口开头各 maxPerSecond 个）
 * - 如需精确限流，可替换为 Guava RateLimiter 或令牌桶实现
 *
 * 使用示例：
 * ```kotlin
 * // 全局最多 50 个事件/秒
 * FlowEventBus.addInterceptor(RateLimitInterceptor(maxPerSecond = 50))
 * ```
 *
 * @param order        执行顺序，默认 40（在其他过滤/变换之后）
 * @param maxPerSecond 每秒允许通过的最大事件数（默认 100）
 */
class RateLimitInterceptor(
    override val order: Int = 40,
    private val maxPerSecond: Int = 100
) : EventInterceptor {
    
    // 当前秒内已通过的事件计数
    // @Volatile 已由 synchronized 提供可见性保证，保留注释仅作说明
    private var count = 0
    
    // 当前计数所属的秒（Unix 毫秒 / 1000）
    private var currentSecond = 0L
    
    override suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>? {
        val nowSecond = System.currentTimeMillis() / 1000
        val allowed = synchronized(this) {
            // 进入新的时间窗口，重置计数器
            if (nowSecond != currentSecond) {
                currentSecond = nowSecond
                count = 0
            }
            if (count >= maxPerSecond) false
            else { count++; true }
        }
        // 未超限 → 继续传递；超限 → 返回 null 丢弃
        return if (allowed) chain.proceed(envelope) else null
    }
}