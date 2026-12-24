package per.goweii.wanandroid.data.remote.dto.developer

import kotlinx.serialization.Serializable

/**
 * 阅读器站点匹配与正文提取规则（`config/reader_rules.json`）。
 *
 * @property altDomain 备用域名（如移动端域名或短链域名）
 * @property altUrlRegex 备用 URL 匹配正则，与 [altDomain] 配套使用
 */
@Serializable
data class ReaderRuleDto(
    val platform: String = "",
    val domain: String = "",
    val urlRegex: String = "",
    val altDomain: String = "",
    val altUrlRegex: String = "",
    val enabled: Boolean = true,
    /**
     * 网站改版后的可热更新提取规则。旧版客户端会忽略未知字段，不会影响既有规则字段。
     */
    val extract: ReaderExtractRuleDto? = null,
)

/**
 * 阅读器 DOM 正文提取规则（各项均为按优先级排列的 CSS 选择器列表）。
 *
 * @property remove 正文抽取前需移除的干扰节点选择器（如广告、推荐阅读栏）
 */
@Serializable
data class ReaderExtractRuleDto(
    val title: List<String> = emptyList(),
    val byline: List<String> = emptyList(),
    val publishedAt: List<String> = emptyList(),
    val content: List<String> = emptyList(),
    val remove: List<String> = emptyList(),
    /** 站点新增懒加载属性时可直接下发，例如 `["data-original-src"]`。 */
    val imageAttrs: List<String> = emptyList(),
)
