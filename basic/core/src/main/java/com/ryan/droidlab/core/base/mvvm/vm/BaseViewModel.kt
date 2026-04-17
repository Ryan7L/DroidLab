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
 * 2. 封装事件发送（避免 UI 层误用）
 * 3. 管理 Channel 生命周期（防止泄漏）
 * 4. 管理 RxLife 生命周期
 *
 * 设计原则：
 * - UI状态：StateFlow（持续状态）
 * - 一次性事件：Channel / SharedFlow
 * - 广播事件：SharedFlow
 */
open class BaseViewModel : ViewModel() {

    // ==================== Rx 生命周期 ====================

    /**
     * RxHttp 生命周期绑定
     */
    protected var rxLife: RxLife? = RxLife.create()

    fun addToRxLife(disposable: Disposable) {
        rxLife?.add(disposable)
    }

    // ==================== StateFlow（UI状态） ====================

    /**
     * 创建 UI 状态流（推荐用于页面状态）
     *
     * 使用场景：
     * - 列表数据
     * - 页面状态（Loading / Success / Error）
     *
     * 特点：
     * - 始终有值
     * - 会重放最新值
     */
    protected fun <T> createUiStateFlow(
        initial: UiState<T> = UiState.Idle
    ): MutableStateFlow<UiState<T>> = MutableStateFlow(initial)

    // ==================== SharedFlow（事件 / 广播） ====================

    /**
     * 创建 SharedFlow
     *
     * 使用场景：
     * 1. 一次性事件（替代 Channel）→ replay = 0
     * 2. 状态广播（类似 StateFlow）→ replay = 1
     *
     * 参数说明：
     * @param replay
     *  - 0：不重放（一次性事件）
     *  - 1：重放最新（类似 StateFlow）
     *
     * @param extraBufferCapacity
     *  - 缓冲区大小（防止无人消费时阻塞）
     *
     * @param onBufferOverflow
     *  - 缓冲溢出策略
     */
    protected fun <T> createEvent(
        replay: Int = 0,
        extraBufferCapacity: Int = 0,
        onBufferOverflow: BufferOverflow = BufferOverflow.SUSPEND
    ): MutableSharedFlow<T> = MutableSharedFlow(
        replay = replay,
        extraBufferCapacity = extraBufferCapacity,
        onBufferOverflow = onBufferOverflow
    )

    // ==================== 生命周期释放 ====================
    override fun onCleared() {
        super.onCleared()
        // 销毁 Rx 生命周期
        rxLife?.destroy()
        rxLife = null
    }
}
sealed class Event<out T> {

    data class Success<T>(val data: T) : Event<T>()

    data class Error(
        val message: String? = null,
        val code: Int? = null,
        val cause: Throwable? = null
    ) : Event<Nothing>()
}
inline fun <T> Event<T>.onSuccess(block: (T) -> Unit): Event<T> {
    if (this is Event.Success) block(data)
    return this
}

inline fun <T> Event<T>.onError(block: (Event.Error) -> Unit): Event<T> {
    if (this is Event.Error) block(this)
    return this
}