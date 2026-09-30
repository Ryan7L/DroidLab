package com.ryan.dev.common.network

import java.io.IOException
import kotlinx.serialization.SerializationException

/**
 * UI 层统一错误模型。
 *
 * 数据层以 `Result.failure(Throwable)` 传递原始异常；收集端通过 [toAppError]
 * 归一成 [AppError] 后再分支（toast / 跳登录 / 自定义 / 忽略）。
 * UI 不应直接 `when (throwable)` 去猜异常类型或 message 字符串。
 *
 * ```kotlin
 * vm.event.collectResult(scope, onError = { error ->
 *     when (error) {
 *         is AppError.Business.NotLoggedIn -> openLogin()
 *         is AppError.Business.NotBetaUser -> showApplyDialog()
 *         is AppError.Network -> toast(error.displayMessage)
 *         else -> Unit  // 忽略
 *     }
 * }) { data -> ... }
 * ```
 */
sealed class AppError {

    /** 可展示给用户的文案 */
    abstract val displayMessage: String

    /** 服务端业务码失败（code ≠ 0） */
    data class Api(
        val code: Int,
        override val displayMessage: String,
    ) : AppError()

    /** 业务语义错误，可按类型分支 */
    sealed class Business(override val displayMessage: String) : AppError() {

        /** 未登录 */
        data object NotLoggedIn : Business("未登录")

        /** 不在内测名单内 */
        data object NotBetaUser : Business("当前用户不在测试名单内")
    }

    /** 网络连接 / 超时 / 解析失败 */
    data class Network(override val displayMessage: String) : AppError()

    /** 未归类异常 */
    data class Unknown(override val displayMessage: String) : AppError()
}

/**
 * 将数据层 [Throwable] 归一为 [AppError]。
 *
 * 映射约定：
 * - [ApiException]        → [AppError.Api]
 * - [BusinessException]   → [AppError.Business]
 * - IOException / 解析异常 → [AppError.Network]
 * - 其他                  → [AppError.Unknown]
 */
fun Throwable.toAppError(): AppError = when (this) {
    is ApiException -> AppError.Api(code, displayMessage)
    is BusinessException.NotLoggedIn -> AppError.Business.NotLoggedIn
    is BusinessException.NotBetaUser -> AppError.Business.NotBetaUser
    is IOException -> AppError.Network(message ?: "网络异常")
    is SerializationException -> AppError.Network("数据解析失败")
    else -> AppError.Unknown(message ?: "未知错误")
}
