package com.ryan.wanandroid.floweventBus

import androidx.lifecycle.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

// ══════════════════════════════════════════════════════════════════════════════
//  FlowEventBusExtensions.kt — 语法糖扩展函数
//
//  分为三组：
//  1. LifecycleOwner 扩展 — Activity / Fragment 使用，生命周期感知，自动取消
//  2. CoroutineScope 扩展 — ViewModel / Repository 使用，Scope 驱动生命周期
//  3. 顶层发布扩展       — 让事件对象直接调用 .publish() / .publishOnce() 等
// ══════════════════════════════════════════════════════════════════════════════

// ══════════════════════════════════════════════════════════════════════════════
//  1. LifecycleOwner 扩展
//     · 使用 repeatOnLifecycle 在指定生命周期状态时激活订阅
//     · 低于 minState（如 Activity 进入后台）时自动暂停接收，防止处理不可见时的 UI 事件
//     · Lifecycle 销毁时 Job 自动取消，无需手动管理
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 订阅全局广播事件（生命周期感知）
 *
 * 在页面达到 [minState]（默认 STARTED，即页面可见）时开始接收事件；
 * 进入后台（STOPPED）时暂停；页面销毁（DESTROYED）时自动取消协程。
 *
 * @param minState 触发订阅的最低生命周期状态
 *   - [Lifecycle.State.CREATED]  → 从 onCreate 开始（后台也接收，慎用于 UI 操作）
 *   - [Lifecycle.State.STARTED]  → 从 onStart 开始（默认，推荐）
 *   - [Lifecycle.State.RESUMED]  → 从 onResume 开始（只在前台接收）
 * @param action 事件处理回调（挂起函数，可安全调用 suspend API）
 *
 * 使用示例（Activity / Fragment）：
 * ```kotlin
 * observeEvent<UserLoginEvent> { event ->
 *     showWelcomeBanner(event.userId)
 * }
 *
 * // 只在 RESUMED 状态接收（如播放状态控制）
 * observeEvent<PlaybackEvent>(Lifecycle.State.RESUMED) { event ->
 *     mediaPlayer.updateState(event)
 * }
 * ```
 */
inline fun <reified T : Any> LifecycleOwner.observeEvent(
    minState: Lifecycle.State = Lifecycle.State.STARTED,
    crossinline action: suspend (T) -> Unit
): Job = lifecycleScope.launch {
    repeatOnLifecycle(minState) {
        FlowEventBus.subscribe<T>().collect { action(it) }
    }
}

/**
 * 订阅全局粘性广播事件（生命周期感知）
 *
 * 页面创建后立即收到该类型最近一条粘性事件（如全局配置、登录状态等），
 * 之后持续接收新发布的同类粘性事件。
 *
 * 使用示例：
 * ```kotlin
 * // Fragment 在 onViewCreated 中调用，立即获取最新配置
 * observeStickyEvent<AppConfigEvent> { config ->
 *     applyTheme(config.darkMode)
 * }
 * ```
 */
inline fun <reified T : Any> LifecycleOwner.observeStickyEvent(
    minState: Lifecycle.State = Lifecycle.State.STARTED,
    crossinline action: suspend (T) -> Unit
): Job = lifecycleScope.launch {
    repeatOnLifecycle(minState) {
        FlowEventBus.subscribeSticky<T>().collect { action(it) }
    }
}

/**
 * 订阅全局单播事件（生命周期感知）
 *
 * 整个 App 中只有一个活跃页面能收到此事件（FIFO 竞争）。
 * 适合导航指令、一次性弹窗等场景。
 *
 * 使用示例：
 * ```kotlin
 * observeOnceEvent<NavigateToDetailEvent> { event ->
 *     findNavController().navigate(event.destination)
 * }
 * ```
 */
inline fun <reified T : Any> LifecycleOwner.observeOnceEvent(
    minState: Lifecycle.State = Lifecycle.State.STARTED,
    crossinline action: suspend (T) -> Unit
): Job = lifecycleScope.launch {
    repeatOnLifecycle(minState) {
        FlowEventBus.subscribeOnce<T>().collect { action(it) }
    }
}

/**
 * 订阅指定作用域内的广播事件（生命周期感知）
 *
 * 与 [observeEvent] 相同，但仅接收来自 [scopeName] Scope 的事件。
 *
 * 使用示例：
 * ```kotlin
 * observeScopedEvent<OrderUpdatedEvent>("order") { event ->
 *     refreshOrderList(event.orderId)
 * }
 * ```
 */
inline fun <reified T : Any> LifecycleOwner.observeScopedEvent(
    scopeName: String,
    minState: Lifecycle.State = Lifecycle.State.STARTED,
    crossinline action: suspend (T) -> Unit
): Job = lifecycleScope.launch {
    repeatOnLifecycle(minState) {
        FlowEventBus.scope(scopeName).subscribe<T>().collect { action(it) }
    }
}

/**
 * 订阅指定作用域内的粘性事件（生命周期感知）
 */
inline fun <reified T : Any> LifecycleOwner.observeScopedStickyEvent(
    scopeName: String,
    minState: Lifecycle.State = Lifecycle.State.STARTED,
    crossinline action: suspend (T) -> Unit
): Job = lifecycleScope.launch {
    repeatOnLifecycle(minState) {
        FlowEventBus.scope(scopeName).subscribeSticky<T>().collect { action(it) }
    }
}

/**
 * 订阅携带完整元数据的信封（生命周期感知）
 *
 * 需要在回调中读取 priority / tag / timestamp 等元数据时使用。
 *
 * ```kotlin
 * observeEnvelopeEvent<PaymentEvent> { envelope ->
 *     logger.log("event=${envelope.id} priority=${envelope.priority} " +
 *                "tag=${envelope.tag} at=${envelope.timestamp}")
 *     handlePayment(envelope.payload)
 * }
 * ```
 */
inline fun <reified T : Any> LifecycleOwner.observeEnvelopeEvent(
    minState: Lifecycle.State = Lifecycle.State.STARTED,
    crossinline action: suspend (EventEnvelope<T>) -> Unit
): Job = lifecycleScope.launch {
    repeatOnLifecycle(minState) {
        FlowEventBus.subscribeEnvelope<T>().collect { action(it) }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
//  2. CoroutineScope 扩展（ViewModel / Repository / 非 UI 层）
//     · 直接绑定到 CoroutineScope 的生命周期（如 viewModelScope / lifecycleScope）
//     · Scope 取消时订阅自动取消
//     · 不使用 repeatOnLifecycle，适合不需要"后台暂停"语义的场景
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 在 CoroutineScope 内订阅全局广播事件
 *
 * 适合 ViewModel、UseCase、Repository 等非 UI 层，
 * 事件处理与 UI 可见性无关（不需要前台才处理的场景）。
 *
 * 使用示例（ViewModel）：
 * ```kotlin
 * class CartViewModel : ViewModel() {
 *     init {
 *         viewModelScope.collectEvent<ProductAddedEvent> { event ->
 *             addToCart(event.productId)
 *         }
 *     }
 * }
 * ```
 */
inline fun <reified T : Any> CoroutineScope.collectEvent(
    crossinline action: suspend (T) -> Unit
): Job = FlowEventBus.subscribe<T>()
    .onEach { action(it) }
    .launchIn(this)

/**
 * 在 CoroutineScope 内订阅全局单播事件
 */
inline fun <reified T : Any> CoroutineScope.collectOnceEvent(
    crossinline action: suspend (T) -> Unit
): Job = FlowEventBus.subscribeOnce<T>()
    .onEach { action(it) }
    .launchIn(this)

/**
 * 在 CoroutineScope 内订阅全局粘性广播事件
 */
inline fun <reified T : Any> CoroutineScope.collectStickyEvent(
    crossinline action: suspend (T) -> Unit
): Job = FlowEventBus.subscribeSticky<T>()
    .onEach { action(it) }
    .launchIn(this)

/**
 * 在 CoroutineScope 内订阅指定 Scope 的广播事件
 *
 * ```kotlin
 * viewModelScope.collectScopedEvent<PaymentEvent>("payment") { event ->
 *     handlePaymentResult(event)
 * }
 * ```
 */
inline fun <reified T : Any> CoroutineScope.collectScopedEvent(
    scopeName: String,
    crossinline action: suspend (T) -> Unit
): Job = FlowEventBus.scope(scopeName).subscribe<T>()
    .onEach { action(it) }
    .launchIn(this)

// ══════════════════════════════════════════════════════════════════════════════
//  3. 顶层发布扩展（发布语法糖）
//     · 让事件对象直接调用 .publish()，无需传 this
//     · 等价于 FlowEventBus.publish(this, ...)
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 广播发布扩展
 *
 * ```kotlin
 * UserLoginEvent("alice", "token").publish()
 * UserLoginEvent("bob", "token").publish(priority = EventPriority.HIGH)
 * ```
 */
suspend inline fun <reified T : Any> T.publish(
    priority: EventPriority = EventPriority.NORMAL,
    tag: String? = null
) = FlowEventBus.publish(this, priority, tag)

/**
 * 粘性广播发布扩展
 *
 * ```kotlin
 * AppConfigEvent(darkMode = true).publishSticky()
 * ```
 */
suspend inline fun <reified T : Any> T.publishSticky(
    priority: EventPriority = EventPriority.NORMAL,
    tag: String? = null
) = FlowEventBus.publishSticky(this, priority, tag)

/**
 * 单播发布扩展
 *
 * ```kotlin
 * NavigateToDetailEvent(itemId = 42L).publishOnce()
 * ```
 */
suspend inline fun <reified T : Any> T.publishOnce(
    priority: EventPriority = EventPriority.NORMAL,
    tag: String? = null
) = FlowEventBus.publishOnce(this, priority, tag)

/**
 * 指定作用域发布扩展
 *
 * ```kotlin
 * PaymentSuccessEvent(orderId = "123").publishToScope("payment")
 * ```
 */
suspend inline fun <reified T : Any> T.publishToScope(
    scopeName: String,
    priority: EventPriority = EventPriority.NORMAL,
    tag: String? = null
) = FlowEventBus.scope(scopeName).publish(this, priority, tag)

/**
 * 指定作用域粘性发布扩展
 */
suspend inline fun <reified T : Any> T.publishStickyToScope(
    scopeName: String,
    priority: EventPriority = EventPriority.NORMAL,
    tag: String? = null
) = FlowEventBus.scope(scopeName).publishSticky(this, priority, tag)

/**
 * 指定作用域单播发布扩展
 */
suspend inline fun <reified T : Any> T.publishOnceToScope(
    scopeName: String,
    priority: EventPriority = EventPriority.NORMAL,
    tag: String? = null
) = FlowEventBus.scope(scopeName).publishOnce(this, priority, tag)