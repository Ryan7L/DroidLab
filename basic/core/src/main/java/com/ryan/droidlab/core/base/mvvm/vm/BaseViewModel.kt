package com.ryan.droidlab.core.base.mvvm.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.reactivex.disposables.Disposable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.core.RxLife

/**
 * BaseViewModel
 *
 * 职责：
 * 1. 提供统一的 Flow 创建方法（State / Event / Broadcast）
 * 2. 封装事件发送（避免 UI 层误用内部 Flow）
 * 3. 管理 Channel 生命周期（防止泄漏）
 * 4. 管理 RxLife 生命周期
 *
 * ┌─────────────────────────────────────────────────────┐
 * │              三种通信载体对比                         │
 * ├──────────────┬──────────────┬───────────────────────┤
 * │              │  StateFlow   │ Channel / SharedFlow  │
 * ├──────────────┼──────────────┼───────────────────────┤
 * │ 典型场景      │ UI 持久状态  │ 一次性事件 / 广播      │
 * │ 是否有初始值  │ 是           │ 否                    │
 * │ 重放行为      │ 最新值       │ Channel:无/SF:可配置  │
 * │ 事件丢失风险  │ 无（覆盖）   │ 需要缓冲策略          │
 * └──────────────┴──────────────┴───────────────────────┘
 */
open class BaseViewModel : ViewModel() {
    
    // ==================== Rx 生命周期 ====================
    
    protected val rxLife: RxLife by lazy { RxLife.create() }
    
    protected fun addToRxLife(disposable: Disposable) {
        rxLife.add(disposable)
    }
    
    // ==================== StateFlow（UI 持久状态） ====================
    
    /**
     * 创建 UI 状态流。
     *
     * 适用场景：列表数据、Loading/Success/Error 等持续状态。
     * 特点：始终有值，新订阅者会立即收到最新状态。
     */
    protected fun <T> createUiStateFlow(
        initial: UiState<T> = UiState.Idle
    ): MutableStateFlow<UiState<T>> = MutableStateFlow(initial)
    
    // ==================== Channel（一次性事件） ====================
    
    /**
     * 创建一次性事件通道。
     *
     * 适用场景：导航、Toast、弹窗等"消费一次即失效"的事件。
     *
     * ★ 防丢失策略：
     * - capacity = UNLIMITED：事件无限缓冲，不会因 UI 未订阅而丢弃。
     *   代价是极端情况下内存增长，实际业务事件量极少，可忽略。
     * - 若希望严格限制缓冲量，可改为 Channel.BUFFERED（默认 64）并
     *   将 onBufferOverflow 改为 BufferOverflow.SUSPEND，
     *   但需确保发送方在协程中调用。
     *
     * ★ 生命周期：
     * - 使用 [receiveAsFlow] 暴露只读视图，防止外部发送事件。
     * - UI 层须配合 [androidx.lifecycle.repeatOnLifecycle] 在
     *   STARTED 状态收集，避免在后台处理 UI 操作。
     */
    protected fun createEventChannel(): Channel<UiEvent> =
        Channel(capacity = Channel.UNLIMITED)
    
    /**
     * 在 [viewModelScope] 中发送事件到 [channel]。
     *
     * 使用协程发送而非 trySend，确保事件一定入队，不会因为
     * 时序问题导致 trySend 返回 false 而静默丢弃。
     */
    protected fun Channel<UiEvent>.send(event: UiEvent) {
        viewModelScope.launch { send(event) }
    }
    
    /**
     * 将 Channel 暴露为只读 Flow，供 UI 层收集。
     *
     * 推荐在子类中封装：
     * ```kotlin
     * private val _eventChannel = createEventChannel()
     * val events: Flow<UiEvent> = _eventChannel.receiveAsFlow()
     * ```
     */
    protected fun Channel<UiEvent>.asEventFlow(): Flow<UiEvent> = receiveAsFlow()
    
    // ==================== SharedFlow（广播事件） ====================
    
    /**
     * 创建广播事件流（SharedFlow）。
     *
     * 适用场景：多个 UI 组件需要同时响应同一事件，如主题切换、全局登录失效、网络状态变化。
     * 与普通 Flow 不同，SharedFlow 支持多订阅者，且可独立控制缓冲与重放行为。
     *
     * ─────────────────────────────────────────────────────────────
     * ★ 参数说明
     * ─────────────────────────────────────────────────────────────
     *
     * @param replay
     *   新订阅者加入时，能立即收到的历史事件条数。
     *   - 0：新订阅者不会收到任何历史事件（适合一次性事件，如导航、Toast）
     *   - 1：新订阅者立即收到最近一条（适合状态广播，如登录状态、网络状态）
     *   - N：新订阅者收到最近 N 条（适合消息列表等需要回溯的场景）
     *   ⚠ replay > 0 时，订阅者重建（如屏幕旋转）会重新收到历史事件，需自行去重或幂等处理。
     *
     * @param capacity
     *   在无订阅者或订阅者处理慢时的缓冲队列大小（对应 extraBufferCapacity）。
     *   缓冲满后触发 DROP_OLDEST 策略，丢弃最旧的事件，发送方永不挂起。
     *   - 1 ：事件频率低、可接受丢弃（如广告曝光、一次性弹窗）
     *   - 16：默认值，适合中等频率事件（如用户操作、页面事件）
     *   - 64+：事件密集且不可丢失（如传感器数据聚合、批量日志上报）
     *   ⚠ 仅当订阅者处理速度跟不上发送速度时缓冲才会积压，通常无需设置过大。
     *
     * ─────────────────────────────────────────────────────────────
     * ★ 溢出策略：DROP_OLDEST（固定，不可配置）
     * ─────────────────────────────────────────────────────────────
     *   缓冲满时丢弃最旧的事件，保证发送方（ViewModel/Repository）永不挂起。
     *   广播场景下订阅者数量不确定，SUSPEND 策略会导致发送方被慢速订阅者阻塞，故不采用。
     *
     * ─────────────────────────────────────────────────────────────
     * ★ SharedFlow vs Channel 选择指南
     * ─────────────────────────────────────────────────────────────
     *   │ 场景                                    │ 推荐方案              │
     *   │ 单一消费者，屏幕旋转后不重放             │ Channel               │
     *   │ 单一消费者，屏幕旋转后需重放             │ SharedFlow(replay=1)  │
     *   │ 多消费者，所有订阅者均需收到             │ SharedFlow            │
     *   │ 多消费者，只需最新状态（StateFlow）      │ StateFlow             │
     *
     * ─────────────────────────────────────────────────────────────
     * ★ 常见场景推荐参数
     * ─────────────────────────────────────────────────────────────
     *   │ 场景                          │ replay │ capacity │ 说明                         │
     *   │ Toast / Snackbar / 导航跳转   │   0    │    1     │ 一次性事件，新订阅者无需补发  │
     *   │ 广告曝光 / 弹窗触发           │   0    │    1     │ 丢失可接受，不阻塞发送方      │
     *   │ 全局登录失效                  │   0    │    1     │ 幂等操作，重复触发无意义      │
     *   │ 全局主题 / 语言切换           │   1    │    1     │ 新订阅者需感知当前状态        │
     *   │ 网络状态变化                  │   1    │    1     │ 同上，订阅即获最新状态        │
     *   │ 用户行为埋点上报              │   0    │   64     │ 批量发送，尽量不丢事件        │
     *   │ 传感器 / 高频数据聚合         │   0    │   128    │ 高吞吐，订阅者按需消费        │
     *
     * 用法示例：
     * ```
     * // ViewModel 中声明
     * private val _toastFlow = createBroadcastFlow<String>(capacity = 1)
     * val toastFlow = _toastFlow.asSharedFlow()
     *
     * fun showToast(msg: String) {
     *     _toastFlow.tryEmit(msg)
     * }
     *
     * // UI 层收集（在 lifecycleScope 或 repeatOnLifecycle 中）
     * viewModel.toastFlow
     *     .flowWithLifecycle(lifecycle, Lifecycle.State.STARTED)
     *     .onEach { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
     *     .launchIn(lifecycleScope)
     * ```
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
     * 在 [viewModelScope] 中向 SharedFlow 发送广播事件。
     *
     * 注意：若 [onBufferOverflow] 为 DROP_OLDEST，此处 emit 不会挂起，
     * 但可能丢弃旧事件；若改为 SUSPEND，需确保在协程中调用以防 ANR。
     */
    protected fun <T> MutableSharedFlow<T>.broadcast(value: T) {
        viewModelScope.launch { emit(value) }
    }
    
    // ==================== 生命周期释放 ====================
    
    override fun onCleared() {
        super.onCleared()
        rxLife.destroy()
    }
}