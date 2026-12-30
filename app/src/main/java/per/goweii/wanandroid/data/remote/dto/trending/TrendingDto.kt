package per.goweii.wanandroid.data.remote.dto.trending

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

/**
 * 每日热点新闻条目（适配 `https://news.orz.ai/api/v1/dailynews/`）。
 *
 * @property publishTime 发布时间文本，格式随上游平台变化，可能为 `null`
 * @property rank 榜单排名（1-based），部分平台可能省略
 * @property score 热度值（不同平台可能返回字符串或数字，使用 [JsonPrimitive] 兼容反序列化）
 */
@Serializable
data class TrendingDto(
    val title: String = "",
    val url: String = "",
    val content: String? = null,
    val desc: String? = null,
    val source: String? = null,
    @SerialName("source_id") val sourceId: String? = null,
    @SerialName("publish_time") val publishTime: String? = null,
    val rank: Int? = null,
    val score: JsonPrimitive? = null,
)

/**
 * 网站基础信息条目（`tools/website-meta`）。
 */
@Serializable
data class WebsiteMetaDto(
    @SerialName("meta_info") val metaInfo: MetaInfoDto = MetaInfoDto(),
    @SerialName("favicon_url") val faviconUrl: String? = null,
)

/**
 * 目标网页解析出的标准 HTML Meta、Open Graph（`og:*`）及 Twitter Card 元数据。
 */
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
    @SerialName("twitter:image") val twitterImage: String? = null,
)
