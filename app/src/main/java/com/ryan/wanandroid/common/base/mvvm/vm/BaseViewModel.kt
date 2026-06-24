package com.ryan.wanandroid.common.base.mvvm.vm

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
 * ViewModel 基类。
 *
 * ═════════════════════════════════════════════════════════════════════
 * ★ 载体选型指南
 * ═════════════════════════════════════════════════════════════════════
 *
 * 遇到一个新的数据/结果，按以下流程判断使用哪种载体：
 *
 *   ┌─ 这个结果需要页面持续展示吗？
 *   │
 *   ├─ 是 ──► StateFlow + UiState        [createUiStateFlow]
 *   │          旋转屏幕不丢失，新订阅立即恢复最新状态
 *   │          示例：列表数据、详情内容、分页状态
 *   │
 *   └─ 否（一次性事件）──► UiEvent
 *                │
 *                ├─ 只有当前页面关心？
 *                │   └─ 是 ──► Channel   [createEventChannel]
 *                │              零丢失，UI 离开前台时自动排队
 *                │              示例：表单提交、删除、支付结果
 *                │
 *                └─ 多个页面都需要感知？
 *                    │
 *                    ├─ 事件丢失用户无感知（通知类）
 *                    │   └─ SharedFlow    [createEventBroadcast]
 *                    │      示例：关注状态同步、Badge 更新
 *                    │
 *                    └─ 事件丢失用户能感知（结果类）
 *                        └─ ⚠️ 重新考虑设计
 *                           多消费者 + 不可丢失 = 本质是持久状态
 *                           应改用 StateFlow + UiState
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 三种载体对比
 * ─────────────────────────────────────────────────────────────────────
 *
 *  载体          搭配       消费者   丢失风险   重放     典型场景
 *  ──────────────────────────────────────────────────────────────────
 *  StateFlow     UiState    多       无        最新值   持久 UI 状态
 *  Channel       UiEvent    单       无        无       一次性操作结果
 *  SharedFlow    UiEvent    多       有 *      无       跨页通知
 *
 *  * SharedFlow 在无订阅者时发送，事件会丢失。
 *    如不可接受，说明这是持久状态，应改用 StateFlow。
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 五种请求模式速查（详见 ViewModelRequest.kt）
 * ─────────────────────────────────────────────────────────────────────
 *
 *  requestAsState()       UiState    单页面   有 Loading   持久展示
 *  requestWithLoading()   UiEvent    单页面   有 Loading   一次性结果
 *  requestAsEvent()       UiEvent    单页面   无 Loading   一次性结果
 *  requestWithBroadcast() UiEvent    多页面   有 Loading   跨页通知
 *  requestAsBroadcast()   UiEvent    多页面   无 Loading   跨页通知
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 登录态失效
 * ─────────────────────────────────────────────────────────────────────
 *
 *  所有请求函数在 onFailure 中自动调用 [handleException]，
 *  遇到 [NeedLoginException] 时触发 [needLoginEvent]，子类无需处理。
 *  在 BaseActivity 中统一监听：
 *
 *  ```kotlin
 *  viewModel.needLoginEvent
 *      .flowWithLifecycle(lifecycle)
 *      .onEach { navigateToLogin() }
 *      .launchIn(lifecycleScope)
 *  ```
 */
open class BaseViewModel : ViewModel() {
    
    // ==================== 登录态失效 ====================
    // 选型说明：
    // - 跳转登录是一次性指令，不需要持续展示         → 不用 StateFlow
    // - 只有当前 Activity 监听，单消费者             → 用 Channel 而非 SharedFlow
    // - Activity 不在前台时丢失可以接受               → 可以丢失 ✓
    // - 多个请求同时返回 -1001 时只需跳转一次         → capacity=1 + DROP_OLDEST 去重
    
    private val _needLoginEvent = Channel<Unit>(
        capacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    
    /**
     * 登录态失效事件，服务端返回 -1001 时自动触发。
     * 在 BaseActivity 中统一监听并跳转登录页，子类无需关心。
     */
    val needLoginEvent: Flow<Unit> = _needLoginEvent.receiveAsFlow()
    
    /**
     * 统一异常拦截，由请求函数在 onFailure 中调用。
     * @return true 表示已拦截，调用方应终止后续错误写入
     */
    internal fun handleException(e: Throwable): Boolean {
        if (e is AuthException) {
            viewModelScope.launch { _needLoginEvent.send(Unit) }
            return true
        }else {
            e.printStackTrace()
        }
        return false
    }
    
    // ==================== RxJava 生命周期（兼容历史代码） ====================
    
    protected val rxLife: RxLife by lazy { RxLife.create() }
    
    protected fun addToRxLife(disposable: Disposable) = rxLife.add(disposable)
    
    // ══════════════════════════════════════════════════════════════════
    // StateFlow：持久状态
    // 用途：需要在页面上持续渲染的数据
    // 特点：始终有值，新订阅立即收到最新状态，旋转屏幕自动恢复
    // ══════════════════════════════════════════════════════════════════
    
    /**
     * 创建持久状态流，搭配 [UiState] 使用。
     *
     * 选型场景：
     * - ✅ 列表/详情页数据加载（Idle → Loading → Success/Error）
     * - ✅ 分页数据（每次加载更多后持续展示累计结果）
     * - ✅ 表单校验状态（实时反馈，页面持续展示）
     * - ❌ 表单提交结果（提交完就走，不需要持续展示 → 用 Channel）
     *
     * ```kotlin
     * private val _listState = createUiStateFlow<List<Article>>()
     * val listState = _listState.asStateFlow()
     *
     * fun loadList() = requestAsState(_listState) {
     *     repository.getList()
     * }
     * ```
     */
    protected fun <T> createUiStateFlow(
        initial: UiState<T> = UiState.Idle,
    ): MutableStateFlow<UiState<T>> = MutableStateFlow(initial)
    
    // ══════════════════════════════════════════════════════════════════
    // Channel：单消费者一次性事件
    // 用途：只有当前页面关心的操作结果
    // 特点：零丢失（UNLIMITED 缓冲），UI 离开前台时排队，回来再消费
    // ══════════════════════════════════════════════════════════════════
    
    /**
     * 创建单消费者事件通道，搭配 [UiEvent] 使用。
     *
     * 选型场景：
     * - ✅ 表单提交结果（用户在等，必须送达）
     * - ✅ 删除/编辑操作结果（完成后关闭页面）
     * - ✅ 支付/下单结果（涉及关键操作，不能丢失）
     * - ✅ 点赞/收藏（只有当前页面需要知道结果）
     * - ❌ 关注后需要通知其他页面 → 用 SharedFlow
     *
     * UI 收集时必须在 STARTED 状态，避免后台触发 UI 操作：
     * ```kotlin
     * private val _submitEvent = createEventChannel<Unit>()
     * val submitEvent = _submitEvent.asEventFlow()
     *
     * fun submit() = requestAsEvent(_submitEvent) { repository.submit(form) }
     *
     * // UI
     * viewModel.submitEvent
     *     .flowWithLifecycle(lifecycle, Lifecycle.State.STARTED) // ← 必须
     *     .collect { event ->
     *         event.onSuccess { navigateBack() }
     *              .onFailure { showError(it.message) }
     *     }
     * ```
     */
    protected fun <T> createEventChannel(): Channel<UiEvent<T>> =
        Channel(capacity = Channel.UNLIMITED)
    
    /**
     * 将 Channel 暴露为只读 Flow，防止外部绕过 ViewModel 直接发送事件。
     */
    protected fun <T> Channel<UiEvent<T>>.asEventFlow(): Flow<UiEvent<T>> =
        receiveAsFlow()
    
    /**
     * 在协程外向 Channel 发送事件（内部自动启动协程）。
     * 协程内请直接使用 suspend 版本的 send。
     */
    protected fun <T> Channel<UiEvent<T>>.send(event: UiEvent<T>) {
        viewModelScope.launch { send(event) }
    }
    
    // ══════════════════════════════════════════════════════════════════
    // SharedFlow：多消费者一次性事件
    // 用途：多个页面需要感知、且事件丢失用户无感知的通知类场景
    // 特点：广播给所有当前订阅者，无订阅者时事件丢失
    // ══════════════════════════════════════════════════════════════════
    
    /**
     * 创建多消费者广播流，搭配 [UiEvent] 使用。
     *
     * 选型场景：
     * - ✅ 关注/取关后，通知所有持有该用户数据的页面更新状态
     * - ✅ 全局 Badge 数量变化通知
     * - ✅ 内容发布后通知列表页刷新
     * - ❌ 表单提交结果（不能丢失 → 用 Channel）
     * - ❌ 多页面都必须收到且不能丢 → 本质是持久状态，用 StateFlow
     *
     * ⚠️ 丢失场景：发送时所有订阅者均不在前台，事件会直接丢弃。
     *    如果这不可接受，说明这个结果是"持久状态"，应改用 [createUiStateFlow]。
     *
     * ```kotlin
     * // SharedViewModel，被多个 Fragment 共享
     * private val _followEvent = createEventBroadcast<Boolean>()
     * val followEvent = _followEvent.asEventFlow()
     *
     * fun follow(userId: Int) = requestAsBroadcast(_followEvent) {
     *     repository.follow(userId)
     * }
     *
     * // 所有持有该用户数据的页面订阅
     * viewModel.followEvent.collect { event ->
     *     event.onData { isFollowing -> updateUI(isFollowing) }
     *          .onFailure { showError(it.message) }
     * }
     * ```
     *
     * @param capacity 缓冲大小。通知类事件低频，默认 16 已够用；
     *                 极低频（全局唯一通知）可设为 1。
     */
    protected fun <T> createEventBroadcast(
        capacity: Int = 16,
    ): MutableSharedFlow<UiEvent<T>> = MutableSharedFlow(
        replay = 0,
        extraBufferCapacity = capacity,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    
    /**
     * 将 SharedFlow 暴露为只读 SharedFlow，防止外部直接发送事件。
     */
    protected fun <T> MutableSharedFlow<UiEvent<T>>.asEventFlow(): SharedFlow<UiEvent<T>> =
        asSharedFlow()
    
    /**
     * 在协程外向 SharedFlow 广播事件（内部自动启动协程）。
     */
    protected fun <T> MutableSharedFlow<UiEvent<T>>.broadcast(event: UiEvent<T>) {
        viewModelScope.launch { emit(event) }
    }
    
    // ==================== 生命周期释放 ====================
    
    override fun onCleared() {
        super.onCleared()
        rxLife.destroy()
    }
}