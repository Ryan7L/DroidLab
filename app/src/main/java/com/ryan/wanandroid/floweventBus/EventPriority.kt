package com.ryan.wanandroid.floweventBus

import java.util.UUID

// ══════════════════════════════════════════════════════════════════════════════
//  EventModels.kt — 事件核心数据模型
//
//  包含：
//  · EventPriority   — 优先级枚举（CRITICAL > HIGH > NORMAL > LOW）
//  · DeliveryMode    — 投递模式（广播 / 粘性广播 / 单播）
//  · EventEnvelope   — 事件信封，包裹业务事件 + 全量元数据
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 事件优先级
 *
 * 优先级决定事件在调度队列中的处理顺序：
 * 数值（[level]）越大，越优先被调度器取出并分发。
 *
 * 建议用法：
 * - [CRITICAL] 系统级紧急事件（网络断开、强制退出登录等）
 * - [HIGH]     用户交互直接触发的重要事件（支付、跳转等）
 * - [NORMAL]   普通业务事件（默认值）
 * - [LOW]      后台同步、埋点等低优先级事件
 */
enum class EventPriority(val level: Int) {
    LOW(0),
    NORMAL(5),
    HIGH(10),
    CRITICAL(20)
}

/**
 * 事件投递模式
 *
 * 决定事件通过哪种底层传输机制分发给订阅者。
 */
enum class DeliveryMode {

    /**
     * 广播（Multicast）
     * 底层：MutableSharedFlow（replay=0）
     * 特性：所有当前活跃订阅者均收到；订阅前发布的事件不会回放
     */
    BROADCAST,

    /**
     * 粘性广播（Sticky Broadcast）
     * 底层：MutableSharedFlow（replay=1）
     * 特性：在 BROADCAST 基础上，新订阅者立即收到该类型最近一条事件
     * 适合：全局配置、登录状态、深色模式等"状态型"事件
     */
    STICKY,

    /**
     * 单播（Unicast / One-Shot）
     * 底层：Channel（FIFO，容量 128）
     * 特性：多个订阅者竞争消费，每条事件**仅被一个**订阅者处理
     * 适合：导航指令、一次性 Toast、支付回调等"指令型"事件
     */
    UNICAST
}

/**
 * 事件信封（Event Envelope）
 *
 * 用信封包裹业务事件对象，附加调度所需的全部元数据。
 * 业务层无需感知信封的存在——订阅侧 API 自动解包，只暴露 [payload]。
 *
 * @param T         业务事件类型（协变，只读）
 * @param payload   实际业务事件对象
 * @param priority  优先级，默认 [EventPriority.NORMAL]
 * @param mode      投递模式，默认 [DeliveryMode.BROADCAST]
 * @param id        全局唯一标识（UUID），用于日志去重与追踪
 * @param timestamp 发布时间戳（Unix 毫秒）
 * @param scope     所属作用域名称；null 表示全局总线
 * @param tag       业务自定义标签，便于日志过滤（如 "payment", "nav"）
 */
data class EventEnvelope<out T : Any>(
    val payload: T,
    val priority: EventPriority = EventPriority.NORMAL,
    val mode: DeliveryMode = DeliveryMode.BROADCAST,
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val scope: String? = null,
    val tag: String? = null
) : Comparable<EventEnvelope<*>> {

    /**
     * 优先级比较实现（供 PriorityBlockingQueue 排序使用）
     * 返回值为负数 → 当前信封优先级更高（排在队列前面）
     */
    override fun compareTo(other: EventEnvelope<*>): Int =
        other.priority.level - this.priority.level

    /** 用于日志的简洁描述，避免打印完整 UUID */
    override fun toString(): String =
        "Envelope(type=${payload::class.simpleName}, " +
            "priority=${priority.name}, mode=${mode.name}, " +
            "id=${id.take(8)}, scope=${scope ?: "global"}" +
            (if (tag != null) ", tag=$tag" else "") + ")"
}

// ─── 内部哨兵类型（对业务层不可见） ──────────────────────────────────────────

/**
 * 粘性事件清除标记
 *
 * 当调用 [FlowEventBus.clearSticky] 时，向粘性流发布此哨兵值以覆盖旧缓存。
 * 订阅侧通过 `filter { it.payload !is StickyCleared }` 自动过滤，业务层无感知。
 *
 * @param clearedType 被清除的业务事件类型
 */
internal data class StickyCleared(val clearedType: kotlin.reflect.KClass<*>)