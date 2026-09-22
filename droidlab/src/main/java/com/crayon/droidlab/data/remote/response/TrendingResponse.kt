package com.crayon.droidlab.data.remote.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 每日热点新闻响应体
 *
 * ```json
 * { "status": "200", "data": [...], "msg": "success" }
 * ```
 */
@Serializable
data class TrendingResponse<T>(
    @SerialName("status") val status: String,
    @SerialName("data") val data: List<T>,
    @SerialName("msg") val msg: String
)

/**
 * 网站基础信息响应体
 *
 * ```json
 * { "status": "200", "data": {...}, "msg": "Success" }
 * ```
 */
@Serializable
data class WebsiteMetaResponse<T>(
    @SerialName("status") val status: String,
    @SerialName("data") val data: T,
    @SerialName("msg") val msg: String
)
