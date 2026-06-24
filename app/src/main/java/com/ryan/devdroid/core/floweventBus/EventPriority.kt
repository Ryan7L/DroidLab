package com.ryan.devdroid.core.floweventBus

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
 * 事件优先级枚举
 *
 * 优先级决定事件在 [PriorityBlockingQueue] 调度队列中的处理顺序。
 * [level] 数值越大，越优先被 `startPriorityDispatcher` 协程取出并分发。
 *
 * 内部原理：[EventEnvelope] 实现了 [Comparable]，其 compareTo 方法依赖 [level]
 * 倒序比较（`other.level - this.level`），使高优先级事件排在队列头部。
 *
 * 建议用法：
 * - [CRITICAL] 系统级紧急事件，如网络断开、强制退出登录、未捕获异常上报等
 * - [HIGH]     用户直接交互触发的重要事件，如支付成功回调、页面跳转指令等
 * - [NORMAL]   普通业务事件（默认值），大多数场景使用此级别即可
 * - [LOW]      后台同步、日志埋点、统计上报等可延迟处理的低优先级事件
 */
enum class EventPriority(val level: Int) {
    LOW(0),      // 最低优先级，后台/埋点类事件
    NORMAL(5),   // 默认优先级，普通业务事件
    HIGH(10),    // 高优先级，用户直接交互触发
    CRITICAL(20) // 最高优先级，系统紧急事件
}

/**
 * 事件投递模式枚举
 *
 * 决定事件通过哪种底层传输机制分发给订阅者。
 * 三种模式对应不同的底层 Flow/Channel 实现，适用于不同的业务语义。
 */
enum class DeliveryMode {
    
    /**
     * 广播模式（Multicast）
     *
     * 底层：[MutableSharedFlow]（replay=0，extraBufferCapacity=256）
     *
     * 语义：
     * - 所有当前**活跃**的订阅者均会收到事件
     * - 订阅前已发布的事件**不会**被回放（replay=0）
     * - 缓冲区满时丢弃最旧事件（DROP_OLDEST）
     *
     * 适合：登录/登出通知、数据刷新信号、UI 状态变更广播等"通知型"事件
     */
    BROADCAST,
    
    /**
     * 粘性广播模式（Sticky Broadcast）
     *
     * 底层：[MutableSharedFlow]（replay=1，每种事件类型独立一个 Flow）
     *
     * 语义：
     * - 在 [BROADCAST] 基础上额外提供**回放**能力
     * - 新订阅者创建时立即收到该类型**最近一条**事件（replay=1 的缓存）
     * - 每种事件类型独立缓存，互不干扰（Fix-3 修复了旧版单 Flow 多类型覆盖问题）
     *
     * 适合：全局配置（深色模式/语言）、登录状态、网络状态等"状态型"事件，
     * 保证新页面打开时立即同步最新状态。
     */
    STICKY,
    
    /**
     * 单播模式（Unicast / One-Shot）
     *
     * 底层：[Channel]（FIFO，容量 128）
     *
     * 语义：
     * - 每条事件**只被一个**订阅者消费（通道语义，竞争接收）
     * - 多个订阅者存在时，先调用 receive 的订阅者获得事件
     * - FIFO 顺序，保证事件不丢失（Channel 背压）
     *
     * 适合：导航跳转指令、一次性 Toast/Dialog、支付回调、下载任务分发等
     * "指令型"事件，要求且仅要求被处理一次的场景。
     */
    UNICAST
}

/**
 * 事件信封（Event Envelope）
 *
 * 用信封模式包裹业务事件对象，附加调度所需的全部元数据。
 * 这种设计将"事件内容"与"投递策略"分离，业务层只关心 [payload]，
 * 调度器只关心信封元数据。
 *
 * 订阅侧 API（subscribe/subscribeSticky 等）会自动解包，业务代码无需
 * 感知 EventEnvelope 的存在；若需读取元数据（如 priority、tag、timestamp），
 * 则使用 [FlowEventBus.subscribeEnvelope] 获取完整信封。
 *
 * @param T         业务事件的类型参数（协变 `out`，确保类型安全）
 * @param payload   实际业务事件对象，不可为 null
 * @param priority  调度优先级，默认 [EventPriority.NORMAL]
 * @param mode      投递模式，默认 [DeliveryMode.BROADCAST]
 * @param id        全局唯一 UUID 字符串，用于日志去重、事件追踪（traceById）
 * @param timestamp 事件发布时的 Unix 毫秒时间戳，用于时序分析和日志
 * @param scope     所属 [ScopedEventBus] 的名称；null 表示全局总线事件
 * @param tag       业务自定义标签（如 "payment"、"nav"），用于日志过滤和路由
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
     * 优先级比较实现，供 [java.util.PriorityBlockingQueue] 自动排序使用。
     *
     * 使用**倒序比较**（`other.level - this.level`）：
     * - 若当前 level > other.level，返回负数 → 当前信封排在队列**前面**（更早处理）
     * - 若当前 level < other.level，返回正数 → 当前信封排在队列**后面**（延迟处理）
     *
     * PriorityBlockingQueue 是最小堆，compareTo 返回负数的元素优先出队，
     * 因此此倒序逻辑使高 level（高优先级）的事件优先被 `take()`。
     */
    override fun compareTo(other: EventEnvelope<*>): Int =
        other.priority.level - this.priority.level
    
    /**
     * 用于日志输出的简洁描述。
     * 刻意截断 UUID（只取前 8 位）避免日志过长，完整 id 可通过 [id] 字段获取。
     */
    override fun toString(): String =
        "Envelope(type=${payload::class.simpleName}, " +
                "priority=${priority.name}, mode=${mode.name}, " +
                "id=${id.take(8)}, scope=${scope ?: "global"}" +
                (if (tag != null) ", tag=$tag" else "") + ")"
}

// ─── 内部哨兵类型（对业务层不可见） ──────────────────────────────────────────

/**
 * 粘性事件清除标记（内部哨兵对象）
 *
 * 当调用 [FlowEventBus.clearSticky] 或 [ScopedEventBus.clearSticky] 时，
 * 框架不直接清空 Flow 的缓存（SharedFlow 的 replay buffer 无法主动清除），
 * 而是向对应类型的粘性流发布此哨兵值，以**覆盖**旧缓存，达到"清除"效果。
 *
 * 订阅侧通过 `filter { it.payload !is StickyCleared }` 自动过滤此哨兵，
 * 业务回调不会被触发，整个清除流程对业务层完全透明。
 *
 * @param clearedType 被清除的业务事件的 KClass，用于日志追踪
 */
internal data class StickyCleared(val clearedType: kotlin.reflect.KClass<*>)