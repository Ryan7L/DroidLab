package com.ryan.devdroid.core.floweventBus

import androidx.lifecycle.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

// ══════════════════════════════════════════════════════════════════════════════
//  FlowEventBusExtensions.kt — 语法糖扩展函数
//
//  设计目标：让业务代码尽量简洁，隐藏协程/Flow 的模板代码。
//
//  分为三组：
//  ┌─────────────────────────────────────────────────────────────────────┐
//  │  1. LifecycleOwner 扩展                                             │
//  │     适用于 Activity / Fragment                                       │
//  │     使用 repeatOnLifecycle，生命周期感知，自动暂停/恢复/取消            │
//  │                                                                     │
//  │  2. CoroutineScope 扩展                                             │
//  │     适用于 ViewModel / Repository / UseCase 等非 UI 层               │
//  │     直接绑定到 CoroutineScope 生命周期，Scope 取消时订阅自动取消         │
//  │                                                                     │
//  │  3. 顶层发布扩展                                                     │
//  │     让事件对象直接调用 .publish()，无需持有 FlowEventBus 引用          │
//  └─────────────────────────────────────────────────────────────────────┘
// ══════════════════════════════════════════════════════════════════════════════

// ══════════════════════════════════════════════════════════════════════════════
//  1. LifecycleOwner 扩展（Activity / Fragment 层使用）
//
//  核心机制：repeatOnLifecycle(minState) { collect { ... } }
//
//  生命周期行为：
//  ┌──────────────┬──────────────────────────────────────────────────────┐
//  │  minState    │  激活时机                     暂停时机                │
//  ├──────────────┼──────────────────────────────────────────────────────┤
//  │  CREATED     │  onCreate()                   onDestroy()            │
//  │  STARTED     │  onStart()（推荐默认值）         onStop()              │
//  │  RESUMED     │  onResume()                   onPause()              │
//  └──────────────┴──────────────────────────────────────────────────────┘
//
//  说明：
//  - 页面进入后台（STOPPED）时自动暂停收集，避免在不可见时处理 UI 事件
//  - 页面销毁（DESTROYED）时 Job 自动取消，无内存泄漏风险
//  - 返回的 Job 可在需要时手动 cancel（提前取消订阅）
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 订阅全局广播事件（生命周期感知版本）
 *
 * 在页面达到 [minState]（默认 STARTED，即 onStart 之后）时开始接收事件；
 * 进入后台（STOPPED）时暂停；页面销毁（DESTROYED）时协程自动取消。
 *
 * 适用于：登录/登出通知、数据刷新、全局提示等广播型 UI 事件。
 *
 * @param T       事件类型（使用 reified 在运行时进行类型过滤）
 * @param minState 触发订阅的最低生命周期状态，默认 STARTED
 * @param action  事件处理回调（挂起函数，可安全调用 suspend API，如 withContext、delay 等）
 * @return        对应的 [Job]，可通过 job.cancel() 提前取消
 *
 * 使用示例：
 * ```kotlin
 * // Fragment.onViewCreated
 * observeEvent<UserLoginEvent> { event ->
 *     showWelcomeBanner(event.userId)  // 页面不可见时不执行
 * }
 *
 * // 只在前台（RESUMED）接收，如播放控制
 * observeEvent<PlaybackEvent>(Lifecycle.State.RESUMED) { event ->
 *     mediaPlayer.updateState(event)
 * }
 * ```
 */
inline fun <reified T : Any> LifecycleOwner.observeEvent(
    minState: Lifecycle.State = Lifecycle.State.STARTED,
    crossinline action: suspend (T) -> Unit
): Job = lifecycleScope.launch {
    // repeatOnLifecycle：
    // - 进入 minState 时，内部 block 启动新协程并开始 collect
    // - 低于 minState 时，取消内部协程（停止 collect）
    // - 再次进入 minState 时，重新启动（订阅是无状态的，不会"遗漏"历史事件，
    //   对于 BROADCAST 模式这是预期行为）
    // - Lifecycle 销毁时，外层 launch Job 取消
    repeatOnLifecycle(minState) {
        FlowEventBus.subscribe<T>().collect { action(it) }
    }
}

/**
 * 订阅全局粘性广播事件（生命周期感知版本）
 *
 * 与 [observeEvent] 的区别：每次进入 [minState]（如页面重新进入前台）时，
 * 立即收到该类型最近一条粘性事件（replay=1 的特性）。
 *
 * 适用于：全局配置（深色模式/语言切换）、登录状态同步等"状态型"事件，
 * 保证页面每次可见时都能获取最新状态。
 *
 * 使用示例：
 * ```kotlin
 * // Fragment.onViewCreated：立即获取并应用最新全局主题
 * observeStickyEvent<AppThemeEvent> { theme ->
 *     applyTheme(theme.isDarkMode)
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
 * 订阅全局单播事件（生命周期感知版本）
 *
 * 单播语义：App 中多个页面同时订阅时，只有当前"抢到"消费权的页面处理该事件。
 * 结合 repeatOnLifecycle，页面进入后台时暂停消费（避免后台页面抢走本属于前台页面的指令）。
 *
 * 适用于：导航跳转指令（避免重复跳转）、一次性 Toast/Dialog、支付回调等场景。
 *
 * 使用示例：
 * ```kotlin
 * observeOnceEvent<NavigateToDetailEvent> { event ->
 *     findNavController().navigate(event.destination)  // 只有一个页面会导航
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
 * 订阅指定作用域内的广播事件（生命周期感知版本）
 *
 * 与 [observeEvent] 相同，但仅接收来自 [scopeName] Scope 发布的事件，
 * 全局总线和其他 Scope 的同类型事件不会触发此回调。
 *
 * 使用示例：
 * ```kotlin
 * observeScopedEvent<OrderUpdatedEvent>("order") { event ->
 *     refreshOrderList(event.orderId)
 * }
 * ```
 *
 * @param scopeName 要订阅的 Scope 名称（大小写敏感，与 publish 端保持一致）
 */
inline fun <reified T : Any> LifecycleOwner.observeScopedEvent(
    scopeName: String,
    minState: Lifecycle.State = Lifecycle.State.STARTED,
    crossinline action: suspend (T) -> Unit
): Job = lifecycleScope.launch {
    repeatOnLifecycle(minState) {
        // 通过 FlowEventBus.scope(scopeName) 获取/创建对应 Scope 后订阅
        FlowEventBus.scope(scopeName).subscribe<T>().collect { action(it) }
    }
}

/**
 * 订阅指定作用域内的粘性广播事件（生命周期感知版本）
 *
 * 新订阅者立即收到该 Scope 内该类型的最近一条粘性事件。
 * 与 [observeScopedEvent] 的区别仅在于底层使用 subscribeSticky（replay=1）。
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
 * 订阅全局广播事件，回调中可访问完整的 [EventEnvelope] 元数据（生命周期感知版本）
 *
 * 与 [observeEvent] 的区别：回调参数是 [EventEnvelope<T>] 而非 T，
 * 可在回调中读取 priority、tag、timestamp、id 等调度元数据。
 *
 * 适用于：需要根据事件优先级差异化处理、需要上报事件 ID 等场景。
 *
 * 使用示例：
 * ```kotlin
 * observeEnvelopeEvent<PaymentEvent> { envelope ->
 *     analyticsService.track(
 *         eventId = envelope.id,
 *         priority = envelope.priority.name,
 *         tag = envelope.tag,
 *         timestamp = envelope.timestamp
 *     )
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
//  2. CoroutineScope 扩展（ViewModel / Repository / UseCase 等非 UI 层）
//
//  与 LifecycleOwner 扩展的核心区别：
//  - 不使用 repeatOnLifecycle（无"后台暂停"语义）
//  - 事件处理不感知 UI 可见性，适合业务逻辑层
//  - 生命周期由传入的 CoroutineScope 管理（如 viewModelScope 在 ViewModel cleared 时取消）
//
//  示意：
//  ┌──────────────────────────────────────────────────────────────┐
//  │  LifecycleOwner 扩展（UI 层）                                  │
//  │    repeatOnLifecycle → 后台暂停，前台恢复                       │
//  │                                                              │
//  │  CoroutineScope 扩展（非 UI 层）                               │
//  │    launchIn → Scope 取消时停止，期间一直接收（含后台）             │
//  └──────────────────────────────────────────────────────────────┘
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 在 [CoroutineScope] 内订阅全局广播事件
 *
 * 适合 ViewModel、UseCase、Repository 等不需要感知 UI 可见性的层，
 * 事件处理在整个 Scope 生命周期内持续进行（含 Activity 进入后台期间）。
 *
 * 使用示例：
 * ```kotlin
 * class CartViewModel : ViewModel() {
 *     init {
 *         // viewModelScope 在 ViewModel.onCleared() 时自动取消
 *         viewModelScope.collectEvent<ProductAddedEvent> { event ->
 *             cartRepository.addProduct(event.productId)
 *         }
 *     }
 * }
 * ```
 *
 * @return [Job]，可手动 cancel() 提前停止订阅
 */
inline fun <reified T : Any> CoroutineScope.collectEvent(
    crossinline action: suspend (T) -> Unit
): Job = FlowEventBus.subscribe<T>()
    .onEach { action(it) }   // onEach 在每个元素上执行 action（类似 forEach）
    .launchIn(this)          // 在 this Scope 中启动收集协程，Scope 取消时自动停止

/**
 * 在 [CoroutineScope] 内订阅全局单播事件
 *
 * 单播语义：多个订阅者竞争消费，每条事件只有一个 launchIn 能处理。
 * 适合 ViewModel 中处理一次性指令（如触发数据刷新、触发导航等）。
 */
inline fun <reified T : Any> CoroutineScope.collectOnceEvent(
    crossinline action: suspend (T) -> Unit
): Job = FlowEventBus.subscribeOnce<T>()
    .onEach { action(it) }
    .launchIn(this)

/**
 * 在 [CoroutineScope] 内订阅全局粘性广播事件
 *
 * 适合 ViewModel 初始化时立即同步最新状态（如用户配置、功能开关等）。
 *
 * 使用示例：
 * ```kotlin
 * class SettingsViewModel : ViewModel() {
 *     init {
 *         // 立即获取最新配置，后续变更也会实时更新
 *         viewModelScope.collectStickyEvent<AppConfigEvent> { config ->
 *             _uiState.update { it.copy(darkMode = config.darkMode) }
 *         }
 *     }
 * }
 * ```
 */
inline fun <reified T : Any> CoroutineScope.collectStickyEvent(
    crossinline action: suspend (T) -> Unit
): Job = FlowEventBus.subscribeSticky<T>()
    .onEach { action(it) }
    .launchIn(this)

/**
 * 在 [CoroutineScope] 内订阅指定 Scope 的广播事件
 *
 * 适合跨模块通信场景中的 ViewModel 层：订阅特定业务 Scope 的事件，
 * 而不受全局总线其他事件的干扰。
 *
 * 使用示例：
 * ```kotlin
 * class OrderViewModel : ViewModel() {
 *     init {
 *         viewModelScope.collectScopedEvent<PaymentCompletedEvent>("payment") { event ->
 *             refreshOrder(event.orderId)
 *         }
 *     }
 * }
 * ```
 *
 * @param scopeName 要订阅的 Scope 名称（与发布端保持一致）
 */
inline fun <reified T : Any> CoroutineScope.collectScopedEvent(
    scopeName: String,
    crossinline action: suspend (T) -> Unit
): Job = FlowEventBus.scope(scopeName).subscribe<T>()
    .onEach { action(it) }
    .launchIn(this)

// ══════════════════════════════════════════════════════════════════════════════
//  3. 顶层发布扩展（发布语法糖）
//
//  将 FlowEventBus.publish(this, ...) 简化为 event.publish(...)
//  让发布代码更符合"领域语言"直觉：
//    旧写法：FlowEventBus.publish(UserLoginEvent("alice"), EventPriority.HIGH)
//    新写法：UserLoginEvent("alice").publish(priority = EventPriority.HIGH)
//
//  注意：这些是 suspend 扩展函数，需要在协程内调用。
//  如果在非协程上下文（如 onClick），使用 publishSync 或包裹在 lifecycleScope.launch 中。
// ══════════════════════════════════════════════════════════════════════════════

/**
 * 广播发布扩展（BROADCAST 模式）
 *
 * 等价于 `FlowEventBus.publish(this, priority, tag)`。
 *
 * 使用示例：
 * ```kotlin
 * // 在协程中
 * UserLoginEvent("alice", token).publish()
 * UserLoginEvent("bob", token).publish(priority = EventPriority.HIGH, tag = "auth")
 * ```
 */
suspend inline fun <reified T : Any> T.publish(
    priority: EventPriority = EventPriority.NORMAL,
    tag: String? = null
) = FlowEventBus.publish(this, priority, tag)

/**
 * 粘性广播发布扩展（STICKY 模式）
 *
 * 等价于 `FlowEventBus.publishSticky(this, priority, tag)`。
 *
 * 使用示例：
 * ```kotlin
 * AppConfigEvent(darkMode = true).publishSticky()
 * NetworkStatusEvent(isConnected = false).publishSticky(priority = EventPriority.HIGH)
 * ```
 */
suspend inline fun <reified T : Any> T.publishSticky(
    priority: EventPriority = EventPriority.NORMAL,
    tag: String? = null
) = FlowEventBus.publishSticky(this, priority, tag)

/**
 * 单播发布扩展（UNICAST 模式）
 *
 * 等价于 `FlowEventBus.publishOnce(this, priority, tag)`。
 *
 * 使用示例：
 * ```kotlin
 * NavigateToDetailEvent(itemId = 42L).publishOnce()
 * ShowToastEvent("操作成功").publishOnce(priority = EventPriority.HIGH)
 * ```
 */
suspend inline fun <reified T : Any> T.publishOnce(
    priority: EventPriority = EventPriority.NORMAL,
    tag: String? = null
) = FlowEventBus.publishOnce(this, priority, tag)

/**
 * 发布到指定 Scope（广播模式）
 *
 * 等价于 `FlowEventBus.scope(scopeName).publish(this, priority, tag)`。
 * 事件仅在 [scopeName] Scope 内的订阅者中分发，不影响全局总线。
 *
 * 使用示例：
 * ```kotlin
 * PaymentSuccessEvent(orderId = "order-123").publishToScope("payment")
 * OrderCreatedEvent(id = "order-456").publishToScope("order", priority = EventPriority.HIGH)
 * ```
 *
 * @param scopeName 目标 Scope 名称
 */
suspend inline fun <reified T : Any> T.publishToScope(
    scopeName: String,
    priority: EventPriority = EventPriority.NORMAL,
    tag: String? = null
) = FlowEventBus.scope(scopeName).publish(this, priority, tag)

/**
 * 发布到指定 Scope（粘性广播模式）
 *
 * 等价于 `FlowEventBus.scope(scopeName).publishSticky(this, priority, tag)`。
 *
 * 使用示例：
 * ```kotlin
 * OrderStatusEvent(status = "processing").publishStickyToScope("order")
 * ```
 */
suspend inline fun <reified T : Any> T.publishStickyToScope(
    scopeName: String,
    priority: EventPriority = EventPriority.NORMAL,
    tag: String? = null
) = FlowEventBus.scope(scopeName).publishSticky(this, priority, tag)

/**
 * 发布到指定 Scope（单播模式）
 *
 * 等价于 `FlowEventBus.scope(scopeName).publishOnce(this, priority, tag)`。
 *
 * 使用示例：
 * ```kotlin
 * // 只有一个订单处理器能消费此事件
 * ProcessOrderCommand(orderId = "order-789").publishOnceToScope("order-processor")
 * ```
 */
suspend inline fun <reified T : Any> T.publishOnceToScope(
    scopeName: String,
    priority: EventPriority = EventPriority.NORMAL,
    tag: String? = null
) = FlowEventBus.scope(scopeName).publishOnce(this, priority, tag)