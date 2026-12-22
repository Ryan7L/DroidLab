package com.crayon.web.reader.extract

import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.reader.quality.ReaderQualityConfig

/**
 * 正文提取器契约。无网络与 Android UI 依赖，可在 JVM 单元测试中直接运行。
 */
interface ArticleExtractor {
    /** 提取器稳定标识，写入提取元数据与诊断日志。 */
    val id: String

    /** 规则版本号；提取逻辑变化时递增以触发正文缓存失效。 */
    val version: Int

    /** 从 [page] 提取候选正文，无法识别时返回 `null` 交由下一个提取器尝试。 */
    fun extract(page: FetchedPage): ExtractedArticle?
}

/**
 * 站点专属提取器。URL 匹配与 DOM 提取规则由宿主注入，核心模块不硬编码业务站点。
 */
interface SiteExtractor : ArticleExtractor {
    val siteId: String

    /** 多个站点提取器同时命中同一 URL 时的尝试优先级，数值越大越先执行。 */
    val priority: Int get() = 0

    /**
     * 可信站点可选的质量门槛覆写（例如短链接周刊页）。
     * 仅作用于当前提取器，不影响通用 Readability 兜底门槛。
     */
    val qualityConfig: ReaderQualityConfig? get() = null

    /** 判断该提取器是否适用于目标 [url]。 */
    fun matches(url: String): Boolean
}

/**
 * 站点 URL 匹配规则：由一个或多个域名加可选路径正则组成，供远程可热更新规则映射使用。
 */
data class SiteExtractorMatch(
    val hosts: List<String>,
    val urlRegex: String? = null,
)
