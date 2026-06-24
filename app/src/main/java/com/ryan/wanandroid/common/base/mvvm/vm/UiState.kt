package com.ryan.wanandroid.common.base.mvvm.vm

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * UI 状态封装类，用于统一管理页面的各种状态流转。
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 状态流转
 * ─────────────────────────────────────────────────────────────────────
 *
 *   Idle → Loading → Success / Error → Idle
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 四种 Success 解包模式
 * ─────────────────────────────────────────────────────────────────────
 *
 * | 扩展函数  | 触发条件                        |
 * |-----------|---------------------------------|
 * | onSuccess | 请求成功（不区分 data 是否为空）|
 * | onData    | 请求成功 且 data != null        |
 * | onEmpty   | 请求成功 且 data == null        |
 * | onError   | 请求失败或发生异常              |
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 空的判断职责在 ViewModel
 * ─────────────────────────────────────────────────────────────────────
 *
 * "数据是否为空"属于业务逻辑，由 ViewModel 在发送前决定，UI 只负责渲染：
 *
 * ```kotlin
 * // ViewModel
 * val list = repository.fetchList()
 * _state.emitSuccess(list.takeIf { it.isNotEmpty() })
 *
 * // UI
 * state.onSuccess { dismissLoading() }
 *      .onData    { showList(it) }   // it: T，编译器保证非 null
 *      .onEmpty   { showEmpty() }
 *      .onError   { showError(it.message) }
 * ```
 *
 * @param T 成功状态携带的数据类型
 */
sealed class UiState<out T> {
    
    /**
     * 初始 / 空闲状态。
     * 页面未发起任何请求，或请求结束后重置时使用。
     */
    data object Idle : UiState<Nothing>()
    
    /**
     * 加载中状态。
     *
     * @param type 加载样式，默认为全屏弹窗 [Type.DIALOG]
     */
    data class Loading(
        val type: Type = Type.DIALOG,
    ) : UiState<Nothing>() {
        
        /**
         * 加载样式枚举。
         * - [DIALOG] 全屏遮罩弹窗，适用于首次加载
         * - [BAR]    顶部/底部进度条，适用于下拉刷新、加载更多
         */
        enum class Type { DIALOG, BAR }
    }
    
    /**
     * 成功状态，携带业务数据。
     *
     * [data] 为 null 表示业务上的"空"（如空列表、无结果），
     * 由 ViewModel 在发送前通过 `takeIf` 等方式决定，UI 无需关心判断逻辑。
     *
     * @param data        业务数据，null 表示空
     * @param isFromCache 数据是否来自缓存，可用于 UI 展示差异化提示
     */
    data class Success<T>(
        val data: T?,
        val isFromCache: Boolean = false,
    ) : UiState<T>()
    
    /**
     * 错误状态，请求失败或发生异常时使用。
     *
     * @param message 错误描述文案，可直接展示给用户
     * @param code    业务错误码或 HTTP 状态码
     * @param cause   原始异常，标记 [@Transient] 使其不参与 equals / hashCode / copy
     */
    data class Error(
        val message: String? = null,
        val code: Int? = null,
        @Transient val cause: Throwable? = null,
    ) : UiState<Nothing>()
}

// ==================== 链式解包扩展 ====================

/**
 * 当状态为 [UiState.Idle] 时执行 [block]，支持链式调用。
 */
fun <T> UiState<T>.onIdle(block: () -> Unit): UiState<T> {
    if (this is UiState.Idle) block()
    return this
}

/**
 * 当状态为 [UiState.Loading] 时执行 [block]，支持链式调用。
 */
fun <T> UiState<T>.onLoading(block: (UiState.Loading) -> Unit): UiState<T> {
    if (this is UiState.Loading) block(this)
    return this
}

/**
 * 当状态为 [UiState.Success] 时执行 [block]，**不区分 data 是否为 null**，支持链式调用。
 *
 * 典型用途：在拿到成功结果后统一做一次性操作（如关闭 Loading），
 * 再交由 [onData] / [onEmpty] 处理数据。
 *
 * 用法：
 * ```kotlin
 * state.onSuccess { dismissLoading() }
 *      .onData    { showList(it) }
 *      .onEmpty   { showEmpty() }
 *      .onError   { showError(it.message) }
 * ```
 */
fun <T> UiState<T>.onSuccess(block: (UiState.Success<T>) -> Unit): UiState<T> {
    if (this is UiState.Success) block(this)
    return this
}

/**
 * 当状态为 [UiState.Success] 且 **data != null** 时执行 [block]，支持链式调用。
 *
 * block 参数类型为 `T & Any`，编译器保证非 null，无需在 block 内部再判空。
 */
fun <T> UiState<T>.onData(block: (T & Any) -> Unit): UiState<T> {
    if (this is UiState.Success) {
        val data = this.data
        if (data != null) block(data)
    }
    return this
}

/**
 * 当状态为 [UiState.Success] 且 **data == null** 时执行 [block]，支持链式调用。
 */
fun <T> UiState<T>.onEmpty(block: (UiState.Success<T>) -> Unit): UiState<T> {
    if (this is UiState.Success && this.data == null) block(this)
    return this
}

/**
 * 当状态为 [UiState.Error] 时执行 [block]，支持链式调用。
 */
fun <T> UiState<T>.onError(block: (UiState.Error) -> Unit): UiState<T> {
    if (this is UiState.Error) block(this)
    return this
}

// ==================== 状态判断属性 ====================

/** 当前是否为加载中状态 */
val <T> UiState<T>.isLoading: Boolean get() = this is UiState.Loading

/** 当前是否为成功状态 */
val <T> UiState<T>.isSuccess: Boolean get() = this is UiState.Success

/** 当前是否为错误状态 */
val <T> UiState<T>.isError: Boolean get() = this is UiState.Error

/**
 * 安全获取成功状态的数据，非 [UiState.Success] 或 data 为 null 时返回 null。
 */
fun <T> UiState<T>.dataOrNull(): T? = (this as? UiState.Success)?.data

/**
 * 用于 when 表达式的穷举辅助属性，强制处理所有分支。
 *
 * 用法：
 * ```kotlin
 * when (state.exhaustive) {
 *     is UiState.Idle    -> { }
 *     is UiState.Loading -> showLoading()
 *     is UiState.Success -> { }
 *     is UiState.Error   -> showError(state.message)
 * }
 * ```
 */
val <T> UiState<T>.exhaustive get() = this

// ==================== MutableStateFlow 赋值扩展 ====================

/**
 * 将状态设置为 [UiState.Loading]。
 *
 * @param type 加载样式，默认 [UiState.Loading.Type.DIALOG]
 */
fun <T> MutableStateFlow<UiState<T>>.emitLoading(
    type: UiState.Loading.Type = UiState.Loading.Type.DIALOG,
) {
    value = UiState.Loading(type)
}

/**
 * 将状态设置为 [UiState.Success]。
 *
 * data 传 null 时 UI 侧 [UiState.onEmpty] 触发，可用 `takeIf` 在发送前决定：
 * ```kotlin
 * _state.emitSuccess(list.takeIf { it.isNotEmpty() })
 * _state.emitSuccess(item.takeIf { it.isValid() })
 * ```
 *
 * @param data        业务数据，null 表示空
 * @param isFromCache 是否来自缓存，默认 false
 */
fun <T> MutableStateFlow<UiState<T>>.emitSuccess(
    data: T?,
    isFromCache: Boolean = false,
) {
    value = UiState.Success(data, isFromCache)
}

/**
 * 将状态设置为 [UiState.Error]。
 *
 * @param message 错误描述
 * @param code    错误码
 * @param cause   原始异常
 */
fun <T> MutableStateFlow<UiState<T>>.emitError(
    message: String? = null,
    code: Int? = null,
    cause: Throwable? = null,
) {
    value = UiState.Error(message, code, cause)
}

/**
 * 将状态重置为 [UiState.Idle]。
 * 通常在页面销毁或重置场景中调用。
 */
fun <T> MutableStateFlow<UiState<T>>.emitIdle() {
    value = UiState.Idle
}