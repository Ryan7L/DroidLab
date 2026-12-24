package per.goweii.wanandroid.data.remote.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 每日热点新闻列表响应体（注意：`status` 为字符串形式，`"200"` 表示成功）。
 *
 * ```json
 * { "status": "200", "data": [...], "msg": "success" }
 * ```
 */
@Serializable
data class TrendingResponse<T>(
    @SerialName("status") val status: String = "",
    @SerialName("data") val data: List<T> = emptyList(),
    @SerialName("msg") val msg: String = "",
) {
    val isSuccess: Boolean
        get() = status == "200"
}

/**
 * 网站基础信息响应体（`status == "200"` 表示成功）。
 *
 * ```json
 * { "status": "200", "data": {...}, "msg": "Success" }
 * ```
 */
@Serializable
data class WebsiteMetaResponse<T>(
    @SerialName("status") val status: String = "",
    @SerialName("data") val data: T? = null,
    @SerialName("msg") val msg: String = "",
) {
    val isSuccess: Boolean
        get() = status == "200"
}
