package per.goweii.wanandroid.data.remote.dto.poetry

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 今日诗词随机句子数据（`https://v2.jinrishici.com/sentence`）。
 *
 * @property popularity 诗句热度权重分值
 * @property matchTags 命中的时间、天气或节气推荐标签
 * @property cacheAt 服务端推荐结果的缓存时间（ISO-8601 字符串）
 */
@Serializable
data class SentenceDataDto(
    @SerialName("id") val id: String? = null,
    @SerialName("content") val content: String? = null,
    @SerialName("popularity") val popularity: Int? = null,
    @SerialName("origin") val origin: OriginDto? = null,
    @SerialName("matchTags") val matchTags: List<String> = emptyList(),
    @SerialName("recommendedReason") val recommendedReason: String? = null,
    @SerialName("cacheAt") val cacheAt: String? = null,
)

/**
 * 推荐诗句对应的原诗出处信息。
 *
 * @property content 原诗全文（按句/段拆分）
 * @property translate 白话译文分段列表；部分诗词可能返回 `null`
 */
@Serializable
data class OriginDto(
    @SerialName("title") val title: String? = null,
    @SerialName("dynasty") val dynasty: String? = null,
    @SerialName("author") val author: String? = null,
    @SerialName("content") val content: List<String>? = null,
    @SerialName("translate") val translate: List<String>? = null,
)
