package com.ryan.droidlab.core.base.mvvm.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.reactivex.disposables.Disposable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.core.RxLife

/**
 * BaseViewModel
 *
 * 职责：
 * 1. 提供统一的 Flow 创建方法（State / Event / Broadcast）
 * 2. 封装事件发送（避免 UI 层误用内部可写引用）
 * 3. 管理 Channel / SharedFlow 生命周期（防止泄漏）
 * 4. 管理 RxLife 生命周期（兼容历史 RxJava 代码）
 * 5. 统一拦截 [AuthException]，暴露 [needLoginEvent] 供 UI 层跳转登录
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 三种通信载体对比
 * ─────────────────────────────────────────────────────────────────────
 *
 * ┌──────────────┬──────────────────┬────────────────────────────────┐
 * │              │  StateFlow        │ Channel / SharedFlow           │
 * ├──────────────┼──────────────────┼────────────────────────────────┤
 * │ 典型场景      │ UI 持久状态       │ 一次性结果事件 / 广播           │
 * │ 是否有初始值  │ 是               │ 否                             │
 * │ 重放行为      │ 最新值（永远）    │ Channel:无 / SharedFlow:可配置 │
 * │ 事件丢失风险  │ 无（覆盖写入）    │ 需要缓冲策略                   │
 * │ 消费者数量    │ 多订阅者均可      │ Channel:单 / SharedFlow:多     │
 * └──────────────┴──────────────────┴────────────────────────────────┘
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 五种请求封装方法速查
 * ─────────────────────────────────────────────────────────────────────
 *
 *   requestAsState()       → 结果写入 StateFlow，页面持久展示
 *   requestWithLoading()   → Loading 用 State，结果用 Channel（单消费者）
 *   requestAsEvent()       → 纯 Channel，无 Loading 遮罩（单消费者）
 *   requestWithBroadcast() → Loading 用 State，结果用 SharedFlow（多消费者）
 *   requestAsBroadcast()   → 纯 SharedFlow，无 Loading 遮罩（多消费者）
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 登录态失效处理
 * ─────────────────────────────────────────────────────────────────────
 *
 *  Repository          BaseViewModel                BaseActivity
 *  code == -1001  →   handleException()        →   needLoginEvent.collect
 *  throw              emit(_needLoginEvent)         navigateToLogin()
 *  NeedLoginException  return true（终止错误流程）
 *
 *  子类无需处理 [NeedLoginException]，BaseActivity 中统一观察：
 *  ```kotlin
 *  viewModel.needLoginEvent
 *      .flowWithLifecycle(lifecycle)
 *      .onEach { navigateToLogin() }
 *      .launchIn(lifecycleScope)
 *  ```
 */
open class BaseViewModel : ViewModel() {
    
    // ==================== 登录态失效 ====================
    
    private val _needLoginEvent = createBroadcastFlow<Unit>(
        replay = 0,
        capacity = 1
    )
    
    /**
     * 登录态失效事件，服务端返回 -1001 时由 [handleException] 触发。
     * 在 BaseActivity / BaseFragment 中统一观察并跳转登录页。
     */
    val needLoginEvent: SharedFlow<Unit> = _needLoginEvent.asSharedFlow()
    
    /**
     * 统一异常拦截入口，由 requestAsState 等请求函数在 onFailure 中调用。
     *
     * - [NeedLoginException] → 触发 [needLoginEvent]，返回 true（调用方终止后续错误流程）
     * - 其他异常             → 返回 false（调用方继续写入 Error 状态或 Failure 事件）
     */
    internal fun handleException(e: Throwable): Boolean {
        if (e is AuthException) {
            viewModelScope.launch { _needLoginEvent.emit(Unit) }
            return true
        }
        return false
    }
    
    // ==================== Rx 生命周期 ====================
    
    /**
     * RxJava 订阅生命周期管理，懒加载——仅在实际使用 RxJava 时才初始化。
     * [onCleared] 时自动销毁，无需手动清理。
     */
    protected val rxLife: RxLife by lazy { RxLife.create() }
    
    /**
     * 将 RxJava [Disposable] 注册到 [rxLife]，ViewModel 销毁时自动取消订阅。
     */
    protected fun addToRxLife(disposable: Disposable) {
        rxLife.add(disposable)
    }
    
    // ==================== StateFlow（UI 持久状态） ====================
    
    /**
     * 创建 UI 持久状态流。
     *
     * 适用场景：列表数据、Loading / Success / Error 等需要在页面上持续渲染的状态。
     * 特点：始终有初始值；新订阅者立即收到最新状态；旋转屏幕后自动恢复。
     *
     * @param initial 初始状态，默认为 [UiState.Idle]
     */
    protected fun <T> createUiStateFlow(
        initial: UiState<T> = UiState.Idle,
    ): MutableStateFlow<UiState<T>> = MutableStateFlow(initial)
    
    // ==================== Channel（单消费者一次性事件） ====================
    
    /**
     * 创建单消费者一次性事件通道。
     *
     * 适用场景：操作结果回调（表单提交、删除、点赞），仅当前页面关心结果。
     *
     * ★ 防丢失策略：
     *   capacity = UNLIMITED，事件无限缓冲。UI 在后台时事件入队等待，
     *   回到前台（STARTED）后按序消费，不会丢失，也不会在后台触发 UI 操作。
     *
     * ★ 与 SharedFlow 的选择：
     *   - 只有当前页面消费结果   → Channel（此方法）
     *   - 多个页面需同时感知结果 → SharedFlow（[createBroadcastFlow]）
     *
     * @param T 事件携带的业务数据类型，对应 [UiEvent] 的泛型参数
     */
    protected fun <T> createEventChannel(): Channel<UiEvent<T>> =
        Channel(capacity = Channel.UNLIMITED)
    
    /**
     * 在 [viewModelScope] 中将事件发送到 Channel。
     *
     * ⚠️ 此扩展在协程外调用时会启动新协程发送，避免 trySend 静默失败。
     *    在协程内部请使用 [sendSuccess] / [sendFailure] 扩展，
     *    直接调用此方法会因扩展优先级导致递归调用自身（栈溢出）。
     */
    protected fun <T> Channel<UiEvent<T>>.send(event: UiEvent<T>) {
        viewModelScope.launch { send(event) }
    }
    
    /**
     * 将 Channel 暴露为只读 Flow，供 UI 层收集，防止外部直接发送事件。
     *
     * 推荐在子类中封装：
     * ```kotlin
     * private val _eventChannel = createEventChannel<List<Item>>()
     * val events: Flow<UiEvent<List<Item>>> = _eventChannel.asEventFlow()
     * ```
     */
    protected fun <T> Channel<UiEvent<T>>.asEventFlow(): Flow<UiEvent<T>> = receiveAsFlow()
    
    // ==================== SharedFlow（多消费者广播事件） ====================
    
    /**
     * 创建多消费者广播事件流。
     *
     * 适用场景：多个 Fragment / Activity 需要同时感知同一操作结果，
     * 如跨页面数据同步、全局状态变更通知。
     *
     * ─────────────────────────────────────────────────────────────
     * ★ 参数说明
     * ─────────────────────────────────────────────────────────────
     *
     * @param replay
     *   新订阅者加入时能立即收到的历史事件条数。
     *   - 0（默认）：新订阅者不接收历史事件，适合一次性结果广播
     *   - 1：新订阅者立即收到最近一条，适合状态类广播（主题、网络状态）
     *   ⚠️ replay > 0 时，屏幕旋转后重订阅会重放历史事件，需自行幂等处理。
     *
     * @param capacity
     *   在订阅者处理慢或无订阅者时的缓冲队列大小（extraBufferCapacity）。
     *   缓冲满后触发 DROP_OLDEST，丢弃最旧事件，发送方永不挂起。
     *   - 1  ：低频事件，可接受丢弃（如全局登录失效、单次弹窗）
     *   - 16 ：默认值，适合中等频率事件（如用户操作反馈）
     *   - 64+：高频批量事件（如埋点上报、传感器数据）
     *
     * ─────────────────────────────────────────────────────────────
     * ★ 常见场景推荐参数
     * ─────────────────────────────────────────────────────────────
     *
     *   │ 场景                      │ replay │ capacity │
     *   │ 操作结果跨页同步           │   0    │    16    │
     *   │ 全局登录失效               │   0    │     1    │
     *   │ 主题 / 语言切换            │   1    │     1    │
     *   │ 网络状态变化               │   1    │     1    │
     *   │ 埋点 / 日志批量上报         │   0    │    64    │
     */
    protected fun <T> createBroadcastFlow(
        replay: Int = 0,
        capacity: Int = 16,
    ): MutableSharedFlow<T> = MutableSharedFlow(
        replay = replay,
        extraBufferCapacity = capacity,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    
    /**
     * 在 [viewModelScope] 中向 SharedFlow 广播事件。
     *
     * 由于 onBufferOverflow = DROP_OLDEST，emit 不会挂起，
     * 但缓冲满时会静默丢弃最旧的事件。
     * 如不允许丢失，请增大 [createBroadcastFlow] 的 capacity。
     */
    protected fun <T> MutableSharedFlow<T>.broadcast(value: T) {
        viewModelScope.launch { emit(value) }
    }
    
    // ==================== 生命周期释放 ====================
    
    override fun onCleared() {
        super.onCleared()
        // rxLife 是懒加载，未使用时不会初始化，直接调用不会有副作用
        rxLife.destroy()
    }
}