package com.crayon.droidlab.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 每日热点新闻条目
 *
 * ```json
 * {
 *   "title": "32岁'母单'女孩：6年相亲百人",
 *   "url": "https://www.baidu.com/s?word=...",
 *   "score": "4955232",
 *   "desc": ""
 * }
 * ```
 */
@Serializable
data class TrendingDto(
    /** 新闻标题 */
    val title: String,
    /** 新闻链接 */
    val url: String,
    /** 热度分数（字符串形式） */
    val score: String? = null,
    /** 新闻摘要，可能为空 */
    val desc: String? = null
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
