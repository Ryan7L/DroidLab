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
     * 创建广播事件流。
     *
     * 适用场景：多个 UI 组件需要同时响应同一事件，如主题切换、全局登录失效。
     *
     * ★ 防丢失策略：
     * - extraBufferCapacity = capacity：在无订阅者或订阅者处理慢时缓冲事件。
     * - onBufferOverflow = DROP_OLDEST：缓冲满时丢弃最旧的事件，
     *   保证发送方不挂起（适合广播场景，订阅者数量不确定）。
     * - replay = 0：广播事件不重放，新订阅者不会收到历史事件。
     *   如需新订阅者也能收到最近 N 条，可调大 replay。
     *
     * ★ 与 Channel 的选择：
     * - 只有一个消费者          → Channel
     * - 多个消费者都需要收到    → SharedFlow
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