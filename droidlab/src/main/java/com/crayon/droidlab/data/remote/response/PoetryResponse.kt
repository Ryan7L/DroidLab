package com.crayon.droidlab.data.remote.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 诗词 API 统一响应体
 *
 * 诗词接口返回格式：
 * ```json
 * { "status": "success", "data": ... }
 * ```
 */
@Serializable
data class PoetryResponse<T>(
    @SerialName("status") val status: String,
    @SerialName("data") val data: T? = null
) {
    val isSuccess: Boolean get() = status == "success"
}
