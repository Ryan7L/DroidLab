package com.ryan.droidlab.core.base.mvvm.vm

import kotlinx.coroutines.flow.MutableStateFlow


/**
 * UI 状态封装类，用于统一管理页面的各种状态流转。
 *
 * 典型状态流转：
 *   Idle → Loading → Success / Empty / Error → Idle
 *
 * @param T 成功状态携带的数据类型
 */
sealed class UiState<out T> {

    /**
     * 初始/空闲状态。
     * 页面未发起任何请求，或请求结束后重置时使用。
     */
    object Idle : UiState<Nothing>()

    /**
     * 加载中状态。
     *
     * @param type 加载样式，默认为全屏弹窗 [Type.DIALOG]
     */
    data class Loading(
        val type: Type = Type.DIALOG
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
     * @param data        业务数据
     * @param isFromCache 数据是否来自缓存，可用于 UI 展示差异化提示
     */
    data class Success<T>(
        val data: T, val isFromCache: Boolean = false
    ) : UiState<T>()

    /**
     * 空状态，请求成功但数据为空（如空列表、null 结果）。
     *
     * @param message 可选的提示文案，如"暂无数据"
     */
    data class Empty(
        val message: String? = null
    ) : UiState<Nothing>()

    /**
     * 错误状态，请求失败或发生异常时使用。
     *
     * @param message 错误描述文案，可直接展示给用户
     * @param code    业务错误码或 HTTP 状态码
     * @param cause   原始异常，标记 [@Transient] 使其不参与序列化
     */
    data class Error(
        val message: String? = null, val code: Int? = null, @Transient val cause: Throwable? = null
    ) : UiState<Nothing>()
}

/**
 * 用于 when 表达式的穷举辅助属性，确保所有分支都被处理。
 *
 * 用法：
 * ```
 * when (state.exhaustive) {
 *     is UiState.Idle    -> ...
 *     is UiState.Loading -> ...
 *     is UiState.Success -> ...
 *     is UiState.Empty   -> ...
 *     is UiState.Error   -> ...
 * }
 * ```
 */
val <T> UiState<T>.exhaustive get() = this

// ==================== UiStateExt.kt ====================

/**
 * 当状态为 [UiState.Success] 时执行 [block]，并透传自身以支持链式调用。
 *
 * 用法：
 * ```
 * state.onSuccess { data -> showList(data) }
 *      .onError   { err  -> showError(err.message) }
 * ```
 */
fun <T> UiState<T>.onSuccess(block: (T) -> Unit): UiState<T> {
    if (this is UiState.Success) block(data)
    return this
}

/**
 * 当状态为 [UiState.Error] 时执行 [block]，并透传自身以支持链式调用。
 */
fun <T> UiState<T>.onError(block: (UiState.Error) -> Unit): UiState<T> {
    if (this is UiState.Error) block(this)
    return this
}

/**
 * 当状态为 [UiState.Loading] 时执行 [block]，并透传自身以支持链式调用。
 */
fun <T> UiState<T>.onLoading(block: (UiState.Loading) -> Unit): UiState<T> {
    if (this is UiState.Loading) block(this)
    return this
}

/**
 * 当状态为 [UiState.Empty] 时执行 [block]，并透传自身以支持链式调用。
 */
fun <T> UiState<T>.onEmpty(block: (UiState.Empty) -> Unit): UiState<T> {
    if (this is UiState.Empty) block(this)
    return this
}

/**
 * 当状态为 [UiState.Idle] 时执行 [block]，并透传自身以支持链式调用。
 */
fun <T> UiState<T>.onIdle(block: () -> Unit): UiState<T> {
    if (this is UiState.Idle) block()
    return this
}

/** 当前是否为加载中状态 */
val <T> UiState<T>.isLoading: Boolean get() = this is UiState.Loading

/** 当前是否为成功状态 */
val <T> UiState<T>.isSuccess: Boolean get() = this is UiState.Success

/**
 * 安全获取成功状态的数据，非 [UiState.Success] 时返回 null。
 */
fun <T> UiState<T>.dataOrNull(): T? = (this as? UiState.Success)?.data

// ==================== MutableStateFlow 赋值扩展 ====================

/**
 * 将状态设置为 [UiState.Loading]。
 *
 * @param type 加载样式，默认 [UiState.Loading.Type.DIALOG]
 */
fun <T> MutableStateFlow<UiState<T>>.emitLoading(
    type: UiState.Loading.Type = UiState.Loading.Type.DIALOG
) {
    value = UiState.Loading(type)
}

/**
 * 将状态设置为 [UiState.Success]。
 *
 * @param data        业务数据
 * @param isFromCache 是否来自缓存，默认 false
 */
fun <T> MutableStateFlow<UiState<T>>.emitSuccess(
    data: T, isFromCache: Boolean = false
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
    message: String? = null, code: Int? = null, cause: Throwable? = null
) {
    value = UiState.Error(message, code, cause)
}

/**
 * 将状态设置为 [UiState.Empty]。
 *
 * @param message 空状态提示文案，如"暂无数据"
 */
fun <T> MutableStateFlow<UiState<T>>.emitEmpty(message: String? = null) {
    value = UiState.Empty(message)
}

/**
 * 将状态重置为 [UiState.Idle]。
 * 通常在页面销毁或重置场景中调用。
 */
fun <T> MutableStateFlow<UiState<T>>.emitIdle() {
    value = UiState.Idle
}

/**
 * 根据数据内容自动决定设置为 [UiState.Success] 或 [UiState.Empty]。
 *
 * 判断逻辑：
 * - [emptyChecker] 返回 true  → [UiState.Empty]
 * - [emptyChecker] 返回 false → [UiState.Success]
 *
 * 默认 [emptyChecker] 规则（见 [isConsideredEmpty]）：
 * | 类型              | 空条件          |
 * |-------------------|-----------------|
 * | Collection / Array | isEmpty()      |
 * | Map               | isEmpty()       |
 * | String            | isBlank()       |
 * | 其他类型          | 永远视为非空    |
 *
 * @param data         业务数据
 * @param emptyMessage 空状态提示文案
 * @param emptyChecker 自定义空判断逻辑，覆盖默认规则
 *
 * 用法：
 * ```
 * // 使用默认规则（列表为空 → Empty）
 * _listState.emitSuccessOrEmpty(items, emptyMessage = "暂无数据")
 *
 * // 自定义规则（分页数据以 items 字段为准）
 * _pageState.emitSuccessOrEmpty(
 *     data         = pageResult,
 *     emptyMessage = "没有更多了",
 *     emptyChecker = { it.items.isEmpty() }
 * )
 * ```
 */
fun <T> MutableStateFlow<UiState<T>>.emitSuccessOrEmpty(
    data: T, emptyMessage: String? = null, emptyChecker: (T) -> Boolean = { it.isConsideredEmpty() }
) {
    value = if (emptyChecker(data)) UiState.Empty(emptyMessage)
    else UiState.Success(data)
}

/**
 * 内置空判断逻辑，覆盖常见集合与字符串类型。
 *
 * - [Collection]、[Array] → [Collection.isEmpty] / [Array.isEmpty]
 * - [Map]                 → [Map.isEmpty]
 * - [String]              → [String.isBlank]（空字符串或纯空白均视为空）
 * - 其他类型              → false（视为非空，交由业务层自定义判断）
 */
private fun <T> T.isConsideredEmpty(): Boolean = when (this) {
    is Collection<*> -> isEmpty()
    is Map<*, *> -> isEmpty()
    is String -> isBlank()
    is Array<*> -> isEmpty()
    else -> false
}