package per.goweii.wanandroid.core.network.error

import per.goweii.wanandroid.core.result.AppResult
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * UI / Repository 层统一网络与业务错误模型。
 *
 * 通过 [Throwable.toAppError] 将底层异常归一为结构化的 [AppError]，
 * 便于 UI 层按类型与错误码进行清晰分支（Toast、跳转登录、重试占位页等）。
 */
sealed class AppError {

    /** 可直接展示给用户的友好文案 */
    abstract val displayMessage: String

    /** 服务端业务码失败（如 WanAndroid errorCode != 0） */
    data class Api(
        val code: Int,
        override val displayMessage: String,
    ) : AppError()

    /** 客户端业务语义错误 */
    data class Business(
        val code: Int,
        override val displayMessage: String,
    ) : AppError()

    /** HTTP 协议层错误（4xx / 5xx） */
    data class Http(
        val statusCode: Int,
        override val displayMessage: String,
    ) : AppError()

    /** 网络连接、超时、SSL 或响应解析失败 */
    data class Network(
        override val displayMessage: String,
    ) : AppError()

    /** 未归类异常 */
    data class Unknown(
        override val displayMessage: String,
    ) : AppError()
}

/**
 * 提取错误对应的整型状态码，无特定码时返回 [AppResult.UNKNOWN_ERROR_CODE]。
 */
val AppError.errorCode: Int
    get() = when (this) {
        is AppError.Api -> code
        is AppError.Business -> code
        is AppError.Http -> statusCode
        is AppError.Network,
        is AppError.Unknown,
        -> AppResult.UNKNOWN_ERROR_CODE
    }

/**
 * 将 [Throwable] 归一为 [AppError]。
 */
fun Throwable.toAppError(): AppError = when (this) {
    is ApiException -> AppError.Api(code, displayMessage)
    is BusinessException -> AppError.Business(code, displayMessage)
    is HttpException -> AppError.Http(
        statusCode = code(),
        displayMessage = resolveHttpErrorMessage(code()),
    )
    is SocketTimeoutException -> AppError.Network("网络连接超时，请稍后重试")
    is UnknownHostException -> AppError.Network("无法连接服务器，请检查网络设置")
    is ConnectException -> AppError.Network("连接服务器失败，请稍后重试")
    is SSLException -> AppError.Network("安全连接失败，请检查系统时间或网络环境")
    is IOException -> AppError.Network("网络异常，请检查网络连接")
    is SerializationException -> AppError.Network("数据解析失败，请稍后重试")
    else -> AppError.Unknown(
        displayMessage = message?.takeIf { it.isNotBlank() } ?: "请求失败，请稍后重试",
    )
}

/**
 * 将 [AppError] 转换为 [AppResult.Error]。
 */
fun AppError.toResultError(throwable: Throwable? = null): AppResult.Error = AppResult.Error(
    message = displayMessage,
    code = errorCode,
    throwable = throwable,
)

/**
 * 将 [AppResult.Error] 还原为结构化 [AppError]。
 */
fun AppResult.Error.toAppError(): AppError =
    throwable?.toAppError() ?: if (code != AppResult.UNKNOWN_ERROR_CODE) {
        AppError.Api(code = code, displayMessage = message)
    } else {
        AppError.Unknown(displayMessage = message)
    }

/**
 * 安全的网络协程调用封装：保留 [CancellationException]，并将其他异常统一映射为 [AppResult.Error]。
 */
suspend inline fun <T> runNetworkCall(
    crossinline block: suspend () -> T,
): AppResult<T> = try {
    AppResult.Success(block())
} catch (cancellationException: CancellationException) {
    throw cancellationException
} catch (throwable: Throwable) {
    throwable.toAppError().toResultError(throwable)
}

private fun resolveHttpErrorMessage(statusCode: Int): String = when (statusCode) {
    400 -> "请求参数有误（400）"
    401 -> "登录状态已失效，请重新登录（401）"
    403 -> "暂无访问权限（403）"
    404 -> "请求资源不存在（404）"
    408 -> "请求超时，请稍后重试（408）"
    429 -> "请求过于频繁，请稍后再试（429）"
    // 配合 NoNetworkInterceptor：离线 onlyIfCached 命中失败时 OkHttp 固定返回 504
    504 -> "当前无网络连接且暂无可用缓存"
    in 500..599 -> "服务器开小差了，请稍后重试（$statusCode）"
    else -> "网络请求失败（HTTP $statusCode）"
}
