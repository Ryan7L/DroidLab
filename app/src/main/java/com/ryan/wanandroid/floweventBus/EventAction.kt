package com.ryan.wanandroid.floweventBus

import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.reflect.KClass

// ══════════════════════════════════════════════════════════════════════════════
//  EventLogger.kt — 事件日志追踪系统
//
//  职责：
//  1. 记录每条事件的完整生命周期：PUBLISH → INTERCEPT → DELIVER / CANCEL
//  2. 内存环形缓冲（最多 [maxEntries] 条），防止 OOM
//  3. 多维查询接口：按类型 / 作用域 / 动作 / 时间范围 / tag 过滤
//  4. 统计接口：总量、取消率、平均分发延迟
//  5. 可自定义输出后端（Logcat / 文件 / 远端上报）
//  6. 生产环境可通过 [EventLoggerConfig.enabled = false] 零开销关闭
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 事件动作类型（记录事件处于生命周期的哪个阶段）
 */
enum class EventAction {
    /** 事件被 publish 调用，进入拦截链之前 */
    PUBLISH,

    /** 事件通过拦截链，已分发给订阅者 */
    DELIVER,

    /** 事件被拦截器取消，未到达任何订阅者 */
    CANCEL,

    /** 事件被拦截器修改（payload 或元数据发生变化） */
    TRANSFORM
}

/**
 * 单条事件日志记录
 *
 * @param envelope       被记录的事件信封快照
 * @param action         此时刻发生的动作
 * @param subscriberCount 分发时的订阅者数量（仅 DELIVER 动作有意义）
 * @param elapsedMs      从 PUBLISH 到 DELIVER 的耗时（仅 DELIVER 动作有意义）
 * @param extra          附加说明文字（如取消原因、拦截器名称等）
 * @param wallClock      日志记录时的真实时间戳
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
 * 日志追踪器配置
 *
 * @param enabled      总开关，false 时所有记录操作直接返回（零开销）
 * @param maxEntries   内存中最多保留的日志条数（环形缓冲），默认 500
 * @param logTag       Logcat 输出使用的 Tag
 * @param sink         自定义输出后端；默认输出到 Logcat Debug 级别
 *                     可替换为：文件写入、Crashlytics 上报、网络发送等
 */
data class EventLoggerConfig(
    val enabled: Boolean = true,
    val maxEntries: Int = 500,
    val logTag: String = "FlowEventBus",
    val sink: (EventLogEntry) -> Unit = { entry ->
        Log.d(entry.envelope.scope?.let { "FlowEventBus[$it]" } ?: "FlowEventBus",
            entry.format())
    }
)

/**
 * 事件日志追踪器
 *
 * 线程安全：所有写操作均通过 [lock] 同步；读操作返回不可变快照。
 *
 * 获取实例：通过 [FlowEventBus.logger] 访问全局追踪器。
 *
 * 使用示例：
 * ```kotlin
 * // 查看最近 10 条 UserLoginEvent 的日志
 * FlowEventBus.logger
 *     .filterByType(UserLoginEvent::class)
 *     .takeLast(10)
 *     .forEach { println(it) }
 *
 * // 查看事件取消率（调试拦截器时有用）
 * println(FlowEventBus.logger.stats())
 * ```
 */
class EventLogger(private val config: EventLoggerConfig = EventLoggerConfig()) {

    // ─── 内部存储（环形缓冲） ──────────────────────────────────────────────────

    private val _entries = ArrayDeque<EventLogEntry>(config.maxEntries + 1)
    private val lock = Any()

    // ─── 统计计数器（AtomicLong，无锁高性能） ─────────────────────────────────

    private val _totalPublished = AtomicLong(0)
    private val _totalDelivered = AtomicLong(0)
    private val _totalCancelled = AtomicLong(0)
    private val _totalElapsedMs = AtomicLong(0)    // 累计分发耗时，用于求平均值

    // ─── 时间格式化 ─────────────────────────────────────────────────────────────

    private val dateFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())

    // ══════════════════════════════════════════════════════════════════════════
    //  记录方法（由 Bus 内部和 LoggingInterceptor 调用，业务层无需直接调用）
    // ══════════════════════════════════════════════════════════════════════════

    /** 记录事件进入总线（拦截链执行前） */
    fun onPublish(envelope: EventEnvelope<*>) {
        if (!config.enabled) return
        _totalPublished.incrementAndGet()
        record(EventLogEntry(envelope, EventAction.PUBLISH))
    }

    /**
     * 记录事件成功分发给订阅者
     *
     * @param subscriberCount 收到此事件的订阅者数量
     * @param elapsedMs       从发布到分发的耗时（毫秒）
     */
    fun onDeliver(envelope: EventEnvelope<*>, subscriberCount: Int, elapsedMs: Long) {
        if (!config.enabled) return
        _totalDelivered.incrementAndGet()
        _totalElapsedMs.addAndGet(elapsedMs)
        record(EventLogEntry(envelope, EventAction.DELIVER, subscriberCount, elapsedMs))
    }

    /**
     * 记录事件被拦截器取消
     *
     * @param reason 取消原因描述（来自拦截器或业务层）
     */
    fun onCancelled(envelope: EventEnvelope<*>, reason: String = "") {
        if (!config.enabled) return
        _totalCancelled.incrementAndGet()
        record(EventLogEntry(envelope, EventAction.CANCEL, extra = reason))
    }

    /**
     * 记录事件被拦截器转换
     *
     * @param interceptorName 执行转换的拦截器类名
     */
    fun onTransformed(envelope: EventEnvelope<*>, interceptorName: String) {
        if (!config.enabled) return
        record(EventLogEntry(envelope, EventAction.TRANSFORM, extra = interceptorName))
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  查询 API
    // ══════════════════════════════════════════════════════════════════════════

    /** 返回当前所有日志的不可变快照（最旧 → 最新） */
    fun snapshot(): List<EventLogEntry> =
        synchronized(lock) { _entries.toList() }

    /**
     * 按事件类型过滤
     * ```kotlin
     * logger.filterByType(UserLoginEvent::class)
     * ```
     */
    fun filterByType(clazz: KClass<*>): List<EventLogEntry> =
        snapshot().filter { it.envelope.payload::class == clazz }

    /**
     * 按作用域过滤
     * ```kotlin
     * logger.filterByScope("user")
     * ```
     */
    fun filterByScope(scope: String): List<EventLogEntry> =
        snapshot().filter { it.envelope.scope == scope }

    /**
     * 按动作类型过滤
     * ```kotlin
     * logger.filterByAction(EventAction.CANCEL) // 查看所有被取消的事件
     * ```
     */
    fun filterByAction(action: EventAction): List<EventLogEntry> =
        snapshot().filter { it.action == action }

    /**
     * 按时间范围过滤
     *
     * @param fromMs 开始时间（Unix 毫秒，含）
     * @param toMs   结束时间（Unix 毫秒，含）
     */
    fun filterByTimeRange(fromMs: Long, toMs: Long): List<EventLogEntry> =
        snapshot().filter { it.wallClock in fromMs..toMs }

    /**
     * 按自定义 tag 过滤
     * ```kotlin
     * logger.filterByTag("payment")
     * ```
     */
    fun filterByTag(tag: String): List<EventLogEntry> =
        snapshot().filter { it.envelope.tag == tag }

    /**
     * 获取指定事件 ID 的全链路日志（从 PUBLISH → DELIVER/CANCEL 的完整轨迹）
     */
    fun traceById(eventId: String): List<EventLogEntry> =
        snapshot().filter { it.envelope.id == eventId }

    // ══════════════════════════════════════════════════════════════════════════
    //  统计 API
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * 返回当前统计摘要
     *
     * 包含：总发布数、总分发数、总取消数、取消率、平均分发延迟
     */
    fun stats(): EventLogStats {
        val published = _totalPublished.get()
        val delivered = _totalDelivered.get()
        val cancelled = _totalCancelled.get()
        val avgElapsed = if (delivered > 0) _totalElapsedMs.get().toDouble() / delivered else 0.0
        val cancelRate = if (published > 0) cancelled.toDouble() / published else 0.0
        return EventLogStats(published, delivered, cancelled, cancelRate, avgElapsed)
    }

    /** 清空所有日志记录（不重置统计计数器） */
    fun clear() = synchronized(lock) { _entries.clear() }

    /** 清空日志并重置所有统计计数器 */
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

    private fun record(entry: EventLogEntry) {
        synchronized(lock) {
            // 环形缓冲：超过上限时移除最旧的一条
            if (_entries.size >= config.maxEntries) _entries.removeFirst()
            _entries.addLast(entry)
        }
        // 输出到配置的 sink（Logcat / 文件 / 网络等）
        try { config.sink(entry) } catch (_: Exception) { /* sink 不应影响主流程 */ }
    }
}

/**
 * 日志统计摘要
 *
 * @param totalPublished  总发布次数
 * @param totalDelivered  总分发次数（成功到达订阅者）
 * @param totalCancelled  总取消次数（被拦截器中止）
 * @param cancelRate      取消率（0.0 ~ 1.0）
 * @param avgDeliveryMs   平均分发耗时（毫秒）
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
 * 将日志条目格式化为可读字符串
 *
 * 格式：[HH:mm:ss.SSS] ACTION [scope] EventType (PRIORITY) id=xxxxxxxx [| extra]
 * 示例：[14:23:05.012] DELIVER [global] UserLoginEvent (NORMAL) id=3f7a1b2c | subscribers=3, 2ms
 */
fun EventLogEntry.format(): String {
    val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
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