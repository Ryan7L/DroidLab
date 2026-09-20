package com.crayon.droidlab.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 *       {
 *
 *           "title": "无状态 LLM 架构深度解析：从 HTTP 协议到上下文工程",
 *           "url": "https://juejin.cn/post/7658665688068816911",
 *           "content": "无状态 LLM 架构深度解析：从 HTTP 协议到上下文工程",
 *           "source": "juejin",
 *           "publish_time": "2026-07-06 11:11:43"
 *       }
 *
 *
 */
@Serializable
data class TrendingDto(
    val title: String,
    val url: String,
    val content: String?,
    val source: String,
    @SerialName("publish_time") val publishTime: String
)
