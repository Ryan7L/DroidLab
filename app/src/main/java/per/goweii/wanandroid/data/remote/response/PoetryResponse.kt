package per.goweii.wanandroid.data.remote.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 今日诗词 API 统一响应体（`status == "success"` 表示请求成功）。
 *
 * ```json
 * {
 *     "status": "success",
 *     "data": ...,
 *     "token": "...",
 *     "ipAddress": "...",
 *     "warning": null
 * }
 * ```
 *
 * @property token 服务端回显的当前会话 Token
 * @property warning 上游返回的告警或限流提示（异常时可优先向用户展示）
 */
@Serializable
data class PoetryResponse<T>(
    @SerialName("status") val status: String = "",
    @SerialName("data") val data: T? = null,
    @SerialName("token") val token: String? = null,
    @SerialName("ipAddress") val ipAddress: String? = null,
    @SerialName("warning") val warning: String? = null,
) {
    val isSuccess: Boolean
        get() = status == "success"
}
