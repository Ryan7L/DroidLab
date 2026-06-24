package com.ryan.devdroid.core.floweventBus

import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.reflect.KClass

// ══════════════════════════════════════════════════════════════════════════════
//  EventLogger.kt — 事件日志追踪系统
//
//  修复记录（相对原版）：
//  [Fix-6] format() 扩展函数每次 new SimpleDateFormat：
//          将 SimpleDateFormat 实例提升为 EventLogger 伴生对象常量复用，
//          原类中的 private val dateFmt 字段（死代码）一并移除。
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 事件动作枚举，描述事件生命周期中每个关键节点的操作类型。
 * 被 [EventLogEntry] 记录，可通过 [EventLogger.filterByAction] 筛选特定阶段的日志。
 */
enum class EventAction {
    /** 事件已进入 enqueue()，即将经过拦截链 */
    PUBLISH,
    /** 事件已通过拦截链并被实际分发到订阅者 Flow/Channel */
    DELIVER,
    /** 事件被拦截链取消（某个 Interceptor 返回 null）*/
    CANCEL,
    /** 事件负载被 [TransformInterceptor] 变换为新对象 */
    TRANSFORM
}

/**
 * 单条事件日志条目，记录一次事件操作的完整快照。
 *
 * 存储于 [EventLogger] 的环形缓冲区（最多 [EventLoggerConfig.maxEntries] 条），
 * 可通过多种维度查询（类型、Scope、时间段、标签、事件 ID 等）。
 *
 * @param envelope       被操作的事件信封，包含 payload、priority、id 等完整元数据
 * @param action         本条日志对应的事件动作阶段（[EventAction]）
 * @param subscriberCount 事件分发时的订阅者数量（仅 DELIVER 阶段有意义）
 * @param elapsedMs      从 dispatch 开始到 emit/send 完成的耗时毫秒（仅 DELIVER 有意义）
 * @param extra          附加信息，CANCEL 时为取消原因，TRANSFORM 时为拦截器名称
 * @param wallClock      本条日志的绝对时间戳（Unix 毫秒），用于 [EventLogger.filterByTimeRange]
 */
data class EventLogEntry(
    val envelope: EventEnvelope<*>,
    val action: EventAction,
    val subscriberCount: Int = 0,
    val elapsedMs: Long = 0L,
    val extra: String? = null,
    val wallClock: Long = System.currentTimeMillis()
)

/**
 * 事件日志器配置
 *
 * 通过此配置类定制 [EventLogger] 的行为，包括启用开关、缓冲容量和日志输出目标。
 *
 * @param enabled    是否启用日志记录（false 时所有 onXxx 方法立即返回，零开销）
 * @param maxEntries 内存中最多保留的日志条目数，超出时移除最旧条目（环形缓冲）
 * @param logTag     Android Logcat 的 Tag 前缀（实际 Tag 会附加 scope 名）
 * @param sink       自定义日志输出函数，默认输出到 Android Logcat（Debug 级别）；
 *                   可替换为文件写入、网络上报、内存存储等任意实现
 */
data class EventLoggerConfig(
    val enabled: Boolean = true,
    val maxEntries: Int = 500,
    val logTag: String = "FlowEventBus",
    val sink: (EventLogEntry) -> Unit = { entry ->
        // 默认 sink：包含 scope 名的 Tag + 格式化日志行
        Log.d(
            entry.envelope.scope?.let { "FlowEventBus[$it]" } ?: "FlowEventBus",
            entry.format()
        )
    }
)

/**
 * 事件日志追踪器
 *
 * 职责：
 * 1. **记录**：被 [LoggingInterceptor] 在事件生命周期各节点调用（onPublish / onDeliver 等）
 * 2. **查询**：提供多维度过滤 API（按类型 / Scope / 动作 / 时间段 / 标签 / ID）
 * 3. **统计**：维护原子计数器，支持 [stats] 聚合报表
 *
 * 线程安全：[_entries] 环形缓冲区通过 [lock] 同步；[AtomicLong] 计数器无锁并发安全。
 *
 * 使用方式：直接访问 [FlowEventBus.logger] 单例，无需自行构造。
 *
 * @param config 日志配置，默认 [EventLoggerConfig]
 */
class EventLogger(private val config: EventLoggerConfig = EventLoggerConfig()) {
    
    // 环形日志缓冲区（超过 maxEntries 时 removeFirst）
    private val _entries = ArrayDeque<EventLogEntry>(config.maxEntries + 1)
    
    // _entries 读写互斥锁（ArrayDeque 非线程安全，需要显式同步）
    private val lock = Any()
    
    // ── 原子计数器（AtomicLong 无锁，高并发场景安全） ────────────────────────
    
    /** 累计发布事件总数（每次 [onPublish] 调用 +1） */
    private val _totalPublished = AtomicLong(0)
    
    /** 累计成功分发事件总数（每次 [onDeliver] 调用 +1） */
    private val _totalDelivered = AtomicLong(0)
    
    /** 累计被拦截取消的事件总数（每次 [onCancelled] 调用 +1） */
    private val _totalCancelled = AtomicLong(0)
    
    /** 所有 DELIVER 操作的累计耗时毫秒（用于计算平均分发耗时） */
    private val _totalElapsedMs = AtomicLong(0)
    
    // ══════════════════════════════════════════════════════════════════════════
    //  记录方法（由 LoggingInterceptor 和内部调度器调用）
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 记录事件进入 enqueue() 的节点（PUBLISH 阶段）。
     * 由 [LoggingInterceptor.intercept] 在拦截链入口处调用。
     */
    fun onPublish(envelope: EventEnvelope<*>) {
        if (!config.enabled) return
        _totalPublished.incrementAndGet()
        record(EventLogEntry(envelope, EventAction.PUBLISH))
    }
    
    /**
     * 记录事件成功分发到 Flow/Channel 的节点（DELIVER 阶段）。
     * 由 [FlowEventBus.dispatchEnvelope] 在 emit/send 完成后调用。
     *
     * @param subscriberCount 当前时刻的活跃订阅者数量（SharedFlow.subscriptionCount）
     * @param elapsedMs       本次分发耗时（从 dispatchEnvelope 开始到 emit 完成）
     */
    fun onDeliver(envelope: EventEnvelope<*>, subscriberCount: Int, elapsedMs: Long) {
        if (!config.enabled) return
        _totalDelivered.incrementAndGet()
        _totalElapsedMs.addAndGet(elapsedMs)
        record(EventLogEntry(envelope, EventAction.DELIVER, subscriberCount, elapsedMs))
    }
    
    /**
     * 记录事件被拦截链取消的节点（CANCEL 阶段）。
     * 由 [LoggingInterceptor.intercept] 在 chain.proceed 返回 null 后调用。
     *
     * @param reason 取消原因描述，由各 Interceptor 提供
     */
    fun onCancelled(envelope: EventEnvelope<*>, reason: String = "") {
        if (!config.enabled) return
        _totalCancelled.incrementAndGet()
        record(EventLogEntry(envelope, EventAction.CANCEL, extra = reason))
    }
    
    /**
     * 记录事件被 [TransformInterceptor] 变换的节点（TRANSFORM 阶段）。
     *
     * @param interceptorName 执行变换的拦截器名称（用于追踪哪个拦截器修改了事件）
     */
    fun onTransformed(envelope: EventEnvelope<*>, interceptorName: String) {
        if (!config.enabled) return
        record(EventLogEntry(envelope, EventAction.TRANSFORM, extra = interceptorName))
    }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  查询 API（返回日志快照，调用时加锁一次性复制，后续操作不阻塞）
    // ══════════════════════════════════════════════════════════════════════════
    
    /** 返回当前所有日志条目的快照列表（加锁复制，调用方可安全迭代） */
    fun snapshot(): List<EventLogEntry> =
        synchronized(lock) { _entries.toList() }
    
    /** 按事件 payload 类型过滤日志（例如只查 LoginEvent 的相关日志） */
    fun filterByType(clazz: KClass<*>): List<EventLogEntry> =
        snapshot().filter { it.envelope.payload::class == clazz }
    
    /** 按 [ScopedEventBus] 的 Scope 名称过滤日志（null scope 为全局总线） */
    fun filterByScope(scope: String): List<EventLogEntry> =
        snapshot().filter { it.envelope.scope == scope }
    
    /** 按 [EventAction] 类型过滤日志（例如只看被取消的事件） */
    fun filterByAction(action: EventAction): List<EventLogEntry> =
        snapshot().filter { it.action == action }
    
    /**
     * 按时间范围过滤日志（基于 [EventLogEntry.wallClock]）
     *
     * @param fromMs 起始时间戳（Unix 毫秒，含）
     * @param toMs   结束时间戳（Unix 毫秒，含）
     */
    fun filterByTimeRange(fromMs: Long, toMs: Long): List<EventLogEntry> =
        snapshot().filter { it.wallClock in fromMs..toMs }
    
    /** 按业务自定义标签过滤日志（对应 [EventEnvelope.tag]） */
    fun filterByTag(tag: String): List<EventLogEntry> =
        snapshot().filter { it.envelope.tag == tag }
    
    /**
     * 按事件 UUID 追踪完整生命周期日志
     *
     * 一条事件从 PUBLISH → DELIVER（或 CANCEL）会产生多条日志，
     * 此方法可一次性获取同一事件的全部相关日志，便于问题排查。
     *
     * @param eventId [EventEnvelope.id] 的完整 UUID 字符串
     */
    fun traceById(eventId: String): List<EventLogEntry> =
        snapshot().filter { it.envelope.id == eventId }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  统计 API
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 返回当前累计统计数据快照（[EventLogStats]）。
     *
     * 统计数据来自原子计数器，调用时无需加锁，轻量高效。
     * 注意：统计不受 [reset] 之外的清理影响（即 [clear] 只清内存日志，不清统计）。
     */
    fun stats(): EventLogStats {
        val published = _totalPublished.get()
        val delivered = _totalDelivered.get()
        val cancelled = _totalCancelled.get()
        val avgElapsed = if (delivered > 0) _totalElapsedMs.get().toDouble() / delivered else 0.0
        val cancelRate = if (published > 0) cancelled.toDouble() / published else 0.0
        return EventLogStats(published, delivered, cancelled, cancelRate, avgElapsed)
    }
    
    /** 清除内存日志缓冲区（不重置计数器，统计数据保留） */
    fun clear() = synchronized(lock) { _entries.clear() }
    
    /** 完全重置：清除日志缓冲区 + 重置所有原子计数器为 0 */
    fun reset() {
        clear()
        _totalPublished.set(0)
        _totalDelivered.set(0)
        _totalCancelled.set(0)
        _totalElapsedMs.set(0)
    }
    
    // ══════════════════════════════════════════════════════════════════════════
    //  内部工具
    // ══════════════════════════════════════════════════════════════════════════
    
    /**
     * 将日志条目存入环形缓冲区，并调用 sink 输出。
     *
     * 线程安全：通过 [lock] 保护 [_entries] 的写操作。
     * Sink 调用在锁外执行，避免 sink 耗时操作阻塞其他写入。
     * Sink 异常被捕获并丢弃，保证日志系统不影响主业务流程。
     */
    private fun record(entry: EventLogEntry) {
        synchronized(lock) {
            // 环形缓冲：超过最大容量时移除最旧条目
            if (_entries.size >= config.maxEntries) _entries.removeFirst()
            _entries.addLast(entry)
        }
        // Sink 在锁外调用，避免死锁；异常静默吞掉
        try { config.sink(entry) } catch (_: Exception) { /* sink 异常不影响主流程 */ }
    }
}

/**
 * 事件总线运行统计报告（不可变快照）
 *
 * 通过 [EventLogger.stats] 获取，反映从上次 [EventLogger.reset] 以来的累计数据。
 *
 * @param totalPublished  累计发布事件总数
 * @param totalDelivered  累计成功分发事件总数
 * @param totalCancelled  累计被拦截取消事件总数
 * @param cancelRate      取消率（0.0 ~ 1.0），cancelRate = cancelled / published
 * @param avgDeliveryMs   平均分发耗时（毫秒），avgDeliveryMs = totalElapsedMs / delivered
 */
data class EventLogStats(
    val totalPublished: Long,
    val totalDelivered: Long,
    val totalCancelled: Long,
    val cancelRate: Double,
    val avgDeliveryMs: Double
) {
    override fun toString(): String =
        "EventLogStats(" +
                "published=$totalPublished, " +
                "delivered=$totalDelivered, " +
                "cancelled=$totalCancelled, " +
                "cancelRate=${"%.1f".format(cancelRate * 100)}%, " +
                "avgDelivery=${"%.2f".format(avgDeliveryMs)}ms)"
}

// ─── EventLogEntry 格式化扩展 ────────────────────────────────────────────────

/**
 * [Fix-6] 日志格式化专用时间格式化器（ThreadLocal 单例）
 *
 * 问题背景：
 * - 原实现在 format() 扩展函数每次调用时 `new SimpleDateFormat(...)`，
 *   高频事件场景下产生大量短生命周期对象，加重 GC 压力。
 * - EventLogger 类中存在 `private val dateFmt` 字段但从未被使用（死代码）。
 *
 * 修复方案：
 * - 将格式化器提升为文件级 ThreadLocal 单例，每个线程各持有一个实例复用。
 * - ThreadLocal 解决了 SimpleDateFormat **非线程安全**的问题（不能共享同一实例）。
 * - 移除 EventLogger 中的死代码 dateFmt 字段。
 */
private val DATE_FORMAT_TL = ThreadLocal.withInitial {
    SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
}

/**
 * 将 [EventLogEntry] 格式化为人类可读的单行日志字符串。
 *
 * 输出格式（示例）：
 * ```
 * [14:23:01.456] DELIVER   [order] PaymentEvent (HIGH) id=a1b2c3d4 | subscribers=3, 2ms
 * [14:23:01.460] CANCEL    [global] LoginEvent (NORMAL) id=e5f6g7h8 | reason=cancelled by interceptor chain
 * ```
 *
 * 字段说明：
 * - `[HH:mm:ss.SSS]`  事件记录时的本地时间（毫秒精度）
 * - `ACTION`          事件动作（PUBLISH/DELIVER/CANCEL/TRANSFORM），对齐 9 个字符
 * - `[scope]`         Scope 名称，全局总线显示 [global]
 * - `EventType`       payload 的简单类名
 * - `(PRIORITY)`      事件优先级名称
 * - `id=xxxxxxxx`     UUID 前 8 位（足够唯一，不冗长）
 * - `| detail`        动作相关附加信息（订阅者数/耗时/取消原因/拦截器名）
 */
fun EventLogEntry.format(): String {
    val fmt = DATE_FORMAT_TL.get()!!
    val time = fmt.format(Date(wallClock))
    val type = envelope.payload::class.simpleName ?: "UnknownEvent"
    val scope = envelope.scope?.let { "[$it]" } ?: "[global]"
    val prio = envelope.priority.name
    val shortId = envelope.id.take(8)
    val base = "[$time] ${action.name.padEnd(9)} $scope $type ($prio) id=$shortId"
    val detail = when (action) {
        EventAction.DELIVER ->
            " | subscribers=$subscriberCount, ${elapsedMs}ms"
        EventAction.CANCEL ->
            if (!extra.isNullOrBlank()) " | reason=$extra" else ""
        EventAction.TRANSFORM ->
            if (!extra.isNullOrBlank()) " | by=$extra" else ""
        else -> ""
    }
    return base + detail
}