package com.ryan.dev.data.remote.dto.trendingdto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 每日热点新闻条目
 *
 * 实际 API 响应（文档标注的 score/desc 字段已不再返回）：
 * ```json
 * {
 *   "title": "Spring AI、LangChain4j、AgentScope、Embabel，哪个AI框架更好？",
 *   "url": "https://juejin.cn/post/...",
 *   "content": "Spring AI、LangChain4j...",
 *   "source": "juejin",
 *   "publish_time": "2026-09-22 14:42:27"
 * }
 * ```
 */
@Serializable
data class TrendingDto(
    /** 新闻标题 */
    val title: String,
    /** 新闻链接 */
    val url: String,
    /** 新闻摘要，部分平台可能为 null */
    val content: String? = null,
    /** 平台代码（如 "juejin"、"baidu"） */
    val source: String? = null,
    /** 发布时间（格式 "yyyy-MM-dd HH:mm:ss"） */
    @SerialName("publish_time") val publishTime: String? = null
)

/**
 * 网站基础信息条目
 *
 * ```json
 * {
 *   "meta_info": {
 *     "title": "V2EX",
 *     "description": "创意工作者的社区。",
 *     "og:image": "/static/icon-192.png",
 *     ...
 *   },
 *   "favicon_url": "https://v2ex.com/static/icon-192.png"
 * }
 * ```
 */
@Serializable
data class WebsiteMetaDto(
    @SerialName("meta_info") val metaInfo: MetaInfoDto,
    @SerialName("favicon_url") val faviconUrl: String? = null
)

@Serializable
data class MetaInfoDto(
    val title: String? = null,
    val description: String? = null,
    val keywords: String? = null,
    val author: String? = null,
    @SerialName("og:title") val ogTitle: String? = null,
    @SerialName("og:description") val ogDescription: String? = null,
    @SerialName("og:image") val ogImage: String? = null,
    @SerialName("og:url") val ogUrl: String? = null,
    @SerialName("twitter:card") val twitterCard: String? = null,
    @SerialName("twitter:title") val twitterTitle: String? = null,
    @SerialName("twitter:description") val twitterDescription: String? = null,
    @SerialName("twitter:image") val twitterImage: String? = null
)
