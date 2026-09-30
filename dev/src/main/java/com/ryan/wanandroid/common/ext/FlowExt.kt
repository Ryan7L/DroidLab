package com.ryan.wanandroid.common.ext

import com.ryan.dev.common.network.AppError
import com.ryan.dev.common.network.toAppError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

fun <T> Flow<T>.collectIn(scope: CoroutineScope, action: suspend (T) -> Unit) {
    scope.launch {
        collect { action(it) }
    }
}

/**
 * 订阅 [Result] 流：成功走 [onSuccess]，失败默认忽略，需要时传 [onError]。
 *
 * [onError] 收到的是归一后的 [AppError]，可按类型分支展示方式。
 *
 * ```kotlin
 * // 忽略错误
 * vm.event.collectResult(scope) { data -> ... }
 *
 * // 统一 toast
 * vm.event.collectResult(scope, onError = { toast(it.displayMessage) }) { data -> ... }
 *
 * // 按错误类型分支
 * vm.event.collectResult(scope, onError = { error ->
 *     when (error) {
 *         is AppError.Business.NotLoggedIn -> openLogin()
 *         else -> toast(error.displayMessage)
 *     }
 * }) { data -> ... }
 * ```
 */
fun <T> Flow<Result<T>>.collectResult(
    scope: CoroutineScope,
    onError: ((AppError) -> Unit)? = null,
    onSuccess: (T) -> Unit,
) {
    collectIn(scope) { result ->
        result
            .onSuccess { onSuccess(it) }
            .onFailure { onError?.invoke(it.toAppError()) }
    }
}