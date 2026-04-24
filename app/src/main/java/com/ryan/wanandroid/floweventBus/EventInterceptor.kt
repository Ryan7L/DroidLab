package com.ryan.wanandroid.floweventBus

import java.util.concurrent.ConcurrentHashMap

// ══════════════════════════════════════════════════════════════════════════════
//  EventInterceptor.kt — 事件拦截链
//
//  设计模式：责任链（Chain of Responsibility）
//
//  工作流程：
//    publish(event)
//        │
//        ▼
//    Interceptor[0].intercept()
//        │  调用 chain.proceed() 传递到下一个
//        ▼
//    Interceptor[1].intercept()
//        │  调用 chain.proceed() 传递到下一个
//        ▼
//       ...
//        │
//        ▼
//    链末尾 → 事件进入优先级队列 → 分发到 Flow/Channel
//
//  任意拦截器返回 null → 事件被取消，不再继续传递
//
//  内置拦截器（按 order 升序）：
//    LoggingInterceptor      (order = MIN_VALUE) — 最先执行，记录原始事件
//    DeduplicationInterceptor(order = 10)        — 时间窗口内去重
//    FilterInterceptor       (order = 20)        — 条件过滤
//    TransformInterceptor    (order = 30)        — 事件内容转换
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 事件拦截器接口
 *
 * 实现此接口可对流经总线的每一条事件进行：
 * - **观察**（记录日志、上报埋点）
 * - **修改**（替换 payload、调整优先级、追加 tag）
 * - **取消**（返回 null，事件不再投递给任何订阅者）
 * - **延迟**（挂起协程，实现限流/节流）
 *
 * @see RealInterceptorChain 实际执行链
 */
interface EventInterceptor {

    /**
     * 执行顺序：数值越小越先执行
     * 建议范围：日志/监控类 ≤ 0；业务过滤类 10~50；转换类 50~100
     */
    val order: Int get() = 0

    /**
     * 拦截并处理事件信封
     *
     * @param envelope 当前流转中的事件信封（含业务事件 + 元数据）
     * @param chain    拦截链句柄，调用 [chain.proceed] 将事件传给下一个拦截器
     * @return 处理后的信封（可以是原信封或新建的修改版）；
     *         返回 **null** 表示取消此事件，后续拦截器和订阅者均不会收到
     */
    suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>?
}

// ──────────────────────────────────────────────────────────────────────────────
//  拦截链接口与实现
// ──────────────────────────────────────────────────────────────────────────────

/**
 * 拦截链句柄
 * 每个拦截器通过此接口获取当前信封并决定是否向下传递
 */
interface InterceptorChain {
    /** 当前正在处理的信封 */
    val envelope: EventEnvelope<*>

    /**
     * 将（可能被修改过的）信封传给链中的下一个拦截器。
     * 若已是链末尾则直接返回信封（表示通过）。
     *
     * @param envelope 传入下一级的信封（通常是入参的原版或修改版）
     * @return 链末尾返回信封；中途被取消返回 null
     */
    suspend fun proceed(envelope: EventEnvelope<*>): EventEnvelope<*>?
}

/**
 * 拦截链的实际实现（内部类，外部不可直接实例化）
 *
 * @param envelope     当前正处理的信封
 * @param interceptors 按 order 排序后的拦截器列表（不可变快照）
 * @param index        当前拦截器在列表中的下标
 */
internal class RealInterceptorChain(
    override val envelope: EventEnvelope<*>,
    private val interceptors: List<EventInterceptor>,
    private val index: Int = 0
) : InterceptorChain {

    override suspend fun proceed(envelope: EventEnvelope<*>): EventEnvelope<*>? {
        // 已到链末尾 → 事件通过，返回最终信封
        if (index >= interceptors.size) return envelope
        // 构建下一级链，index + 1
        val nextChain = RealInterceptorChain(envelope, interceptors, index + 1)
        // 交给当前拦截器处理，由其决定是否调用 nextChain.proceed()
        return interceptors[index].intercept(envelope, nextChain)
    }
}

// ══════════════════════════════════════════════════════════════════════════════
//  内置拦截器
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 日志拦截器（内置，默认启用）
 *
 * 位于拦截链最前端（order = MIN_VALUE），记录事件的原始状态。
 * 即使后续拦截器取消了事件，日志仍会记录"已取消"的状态。
 *
 * @param logger 日志追踪器实例（由 FlowEventBus 持有并注入）
 */
class LoggingInterceptor(
    override val order: Int = Int.MIN_VALUE,
    private val logger: EventLogger
) : EventInterceptor {

    override suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>? {
        // 记录"发布"事件（在拦截链最开始）
        logger.onPublish(envelope)

        val result = chain.proceed(envelope)

        // 若下游拦截器取消了事件，记录"已取消"
        if (result == null) {
            logger.onCancelled(envelope, reason = "cancelled by interceptor chain")
        }
        return result
    }
}

/**
 * 去重拦截器
 *
 * 在 [windowMs] 时间窗口内，相同类型的事件只允许通过一次。
 * 适合防止快速重复点击、网络抖动导致的重复事件等场景。
 *
 * 注意：去重粒度为「事件类型」，不区分 payload 内容。
 * 若需按内容去重，请自行实现或继承此类重写 [getDedupeKey]。
 *
 * @param windowMs   去重时间窗口（毫秒），窗口内重复事件被丢弃，默认 300ms
 */
open class DeduplicationInterceptor(
    override val order: Int = 10,
    private val windowMs: Long = 300L
) : EventInterceptor {

    // key = 去重键；value = 上次通过的时间戳（毫秒）
    private val lastPassTimestamps = ConcurrentHashMap<String, Long>()

    override suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>? {
        val key = getDedupeKey(envelope)
        val now = System.currentTimeMillis()
        val lastPass = lastPassTimestamps[key] ?: 0L

        return if (now - lastPass < windowMs) {
            // 在去重窗口内 → 丢弃
            null
        } else {
            // 更新时间戳，允许通过
            lastPassTimestamps[key] = now
            chain.proceed(envelope)
        }
    }

    /**
     * 获取去重键（可重写以实现按内容去重）
     * 默认使用「作用域 + 事件类型全名」作为键
     */
    protected open fun getDedupeKey(envelope: EventEnvelope<*>): String =
        "${envelope.scope ?: "global"}:${envelope.payload::class.qualifiedName}"
}

/**
 * 条件过滤拦截器
 *
 * 只有满足 [predicate] 条件的事件才能继续传递；不满足则静默丢弃（返回 null）。
 *
 * 使用示例：
 * ```kotlin
 * // 只允许已登录状态下发出的事件通过
 * FlowEventBus.addInterceptor(FilterInterceptor { envelope ->
 *     authManager.isLoggedIn || envelope.payload !is AuthRequiredEvent
 * })
 * ```
 *
 * @param predicate 过滤条件，挂起函数（可调用 suspend API）；返回 true 则通过
 */
class FilterInterceptor(
    override val order: Int = 20,
    private val predicate: suspend (EventEnvelope<*>) -> Boolean
) : EventInterceptor {

    override suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>? =
        if (predicate(envelope)) chain.proceed(envelope) else null
}

/**
 * 事件转换拦截器
 *
 * 允许在不改变事件类型的前提下修改信封元数据（优先级、tag、scope 等）。
 * 若需要修改 payload 内容，业务层应在发布前处理，而非依赖此拦截器。
 *
 * 使用示例：
 * ```kotlin
 * // 将所有来自 "debug" tag 的事件强制降级为 LOW 优先级
 * FlowEventBus.addInterceptor(TransformInterceptor { envelope ->
 *     if (envelope.tag == "debug")
 *         envelope.copy(priority = EventPriority.LOW)
 *     else
 *         envelope
 * })
 * ```
 *
 * @param transform 转换函数，接收原信封，返回新信封（不可返回 null，如需取消请用 [FilterInterceptor]）
 */
class TransformInterceptor(
    override val order: Int = 30,
    private val transform: suspend (EventEnvelope<*>) -> EventEnvelope<*>
) : EventInterceptor {

    override suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>? = chain.proceed(transform(envelope))
}

/**
 * 限流拦截器（令牌桶算法简化版）
 *
 * 全局限制每秒最多允许 [maxPerSecond] 条事件通过，超过则丢弃。
 * 适合防止事件风暴（Event Storm）场景。
 *
 * @param maxPerSecond 每秒允许通过的最大事件数量
 */
class RateLimitInterceptor(
    override val order: Int = 40,
    private val maxPerSecond: Int = 100
) : EventInterceptor {

    // 当前秒内已通过的事件计数
    @Volatile private var count = 0
    // 当前计数对应的秒数（Unix 时间戳 / 1000）
    @Volatile private var currentSecond = 0L

    override suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>? {
        val nowSecond = System.currentTimeMillis() / 1000
        synchronized(this) {
            if (nowSecond != currentSecond) {
                // 进入新的一秒，重置计数
                currentSecond = nowSecond
                count = 0
            }
            if (count >= maxPerSecond) return null // 超出限流，丢弃
            count++
        }
        return chain.proceed(envelope)
    }
}