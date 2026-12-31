package per.goweii.wanandroid.core.network.error

/**
 * 服务端业务异常封装类。
 *
 * 将服务端返回的非成功业务码（如 WanAndroid 的 errorCode != 0）封装为 [Exception]，
 * 便于在协程和统一错误处理链中按业务码分发处理。
 *
 * @param code           服务端业务错误码（如 WanAndroid 的 -1001 表示登录态失效）
 * @param displayMessage 展示给用户的友好提示文案
 * @param message        内部调试用原始错误信息，默认与 [displayMessage] 相同
 * @param cause          原始异常原因（可选）
 */
class ApiException(
    val code: Int,
    displayMessage: String?,
    message: String? = displayMessage,
    cause: Throwable? = null,
) : Exception(message, cause) {
    
    val displayMessage: String = displayMessage?.takeIf { it.isNotBlank() }
        ?: "请求失败（错误码：$code）"
    
    override fun toString(): String =
        "ApiException(code=$code, displayMessage='$displayMessage', message='$message')"
}

/**
 * 客户端业务语义异常基类。
 *
 * 与 [ApiException]（服务端返回业务错误码）区分：此类异常通常在发起请求前或业务编排中产生，
 * 可通过 [code] 或自定义子类区分具体业务场景。
 *
 * 示例：
 * ```kotlin
 * class NotLoggedInException : BusinessException("请先登录", code = -1001)
 * ```
 *
 * @param displayMessage 展示给用户的友好提示文案
 * @param code           可选业务错误码，默认 [DEFAULT_CODE]
 * @param message        内部调试信息，默认与 [displayMessage] 相同
 * @param cause          原始异常原因（可选）
 */
open class BusinessException(
    val displayMessage: String,
    val code: Int = DEFAULT_CODE,
    message: String = displayMessage,
    cause: Throwable? = null,
) : Exception(message, cause) {
    
    companion object {
        const val DEFAULT_CODE = -1
    }
}
