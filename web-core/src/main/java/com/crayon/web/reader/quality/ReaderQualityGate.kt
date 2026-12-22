package com.crayon.web.reader.quality

import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.util.ContentUtils
import java.util.Locale
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * 正文质量门槛配置。
 *
 * @property minTextLength 纯文本最小字符数。
 * @property maxLinkDensity 链接文本占总文本的最大比例（`0f..1f`），用于过滤导航/列表页。
 * @property minBlockCount 最少需包含的有效内容块数（段落、代码块、标题、列表、表格或图片等）。
 */
data class ReaderQualityConfig(
    val minTextLength: Int = 200,
    val maxLinkDensity: Float = 0.55f,
    val minBlockCount: Int = 1,
)

/**
 * 单次质量校验结果，[reason] 在未通过时携带诊断标识。
 */
data class QualityCheckResult(
    val passed: Boolean,
    val reason: String?,
    val diagnostics: Map<String, String> = emptyMap(),
)

/**
 * 正文候选质量门槛：拦截导航页、广告页、登录墙与验证码页，防止错误进入阅读模式。
 */
class ReaderQualityGate(
    private val config: ReaderQualityConfig = ReaderQualityConfig(),
) {

    /** 校验 [article] 是否达到可读正文标准；可通过 [overrideConfig] 为特定可信站点放宽或收紧门槛。 */
    fun check(
        article: ExtractedArticle,
        overrideConfig: ReaderQualityConfig? = null,
    ): QualityCheckResult {
        val activeConfig = overrideConfig ?: config
        val title = ContentUtils.collapseWhitespace(article.title)
        if (title.isBlank()) {
            return QualityCheckResult(false, "title_empty")
        }

        val body = Jsoup.parseBodyFragment(article.contentHtml).apply {
            // 候选正文可能夹带内联样式或脚本（如掘金 markdown-body），需剔除后再统计字数与结构块。
            select("script, style, noscript, template, iframe, object, embed, svg, canvas, nav, footer, aside, form").remove()
        }
        val text = ContentUtils.collapseWhitespace(body.text())
        val textLength = text.length
        if (textLength < activeConfig.minTextLength) {
            return QualityCheckResult(
                false,
                "text_too_short",
                mapOf("textLength" to textLength.toString(), "minTextLength" to activeConfig.minTextLength.toString()),
            )
        }

        // 正文较短时才扫描全文反爬/登录墙关键词，避免误杀讨论 HTTP 403/验证码的长技术文章。
        if (looksLikeAccessWall(title) || (textLength < ACCESS_WALL_BODY_SCAN_LIMIT && looksLikeAccessWall(text))) {
            return QualityCheckResult(false, "access_or_verification_page")
        }

        val linkTextLength = body.select("a").sumOf { ContentUtils.collapseWhitespace(it.text()).length }
        val linkDensity = linkTextLength.toFloat() / textLength.coerceAtLeast(1)
        if (linkDensity > activeConfig.maxLinkDensity) {
            return QualityCheckResult(
                false,
                "link_density_too_high",
                mapOf("linkDensity" to "%.3f".format(Locale.US, linkDensity)),
            )
        }

        val blockCount = body.select("p, pre, blockquote, h1, h2, h3, h4, h5, h6, li, table, figure")
            .count { hasReadableContent(it) }
        if (blockCount < activeConfig.minBlockCount) {
            return QualityCheckResult(
                false,
                "not_enough_blocks",
                mapOf("blockCount" to blockCount.toString(), "minBlockCount" to activeConfig.minBlockCount.toString()),
            )
        }

        return QualityCheckResult(
            true,
            null,
            mapOf("textLength" to textLength.toString(), "blockCount" to blockCount.toString()),
        )
    }

    private fun hasReadableContent(element: Element): Boolean =
        element.text().isNotBlank() || element.select("img").isNotEmpty()

    private fun looksLikeAccessWall(value: String): Boolean {
        val normalized = value.lowercase(Locale.ROOT)
        return ACCESS_WALL_MARKERS.any { normalized.contains(it) }
    }

    private companion object {
        const val ACCESS_WALL_BODY_SCAN_LIMIT = 800

        val ACCESS_WALL_MARKERS = listOf(
            "请登录后查看",
            "登录后查看全文",
            "请输入验证码",
            "访问过于频繁",
            "环境异常，请稍后重试",
            "just a moment...",
            "checking your browser before accessing",
            "enable javascript and cookies to continue",
            "403 forbidden",
            "404 not found",
            "verify you are human",
        )
    }
}
