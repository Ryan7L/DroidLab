package per.goweii.wanandroid.domain.model.developer

import kotlinx.serialization.Serializable

/**
 * 正文阅读器站点匹配规则领域模型，用于识别文章来源平台并套用对应正文提取策略。
 */
@Serializable
data class ReaderRuleModel(
    /** 站点平台标识（如 `juejin`、`csdn`、`jianshu`）。 */
    val platform: String,
    /** 目标站点域名匹配串。 */
    val domain: String,
    /** 匹配文章详情页 URL 的正则表达式。 */
    val regex: String
)
