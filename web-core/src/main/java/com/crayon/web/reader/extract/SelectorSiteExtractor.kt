package com.crayon.web.reader.extract

import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * 基于 CSS Selector 声明式规则的站点提取器，供远程热更新规则使用。
 *
 * 规则仅包含 URL 匹配与选择器，不执行任何脚本；单条非法选择器会被安全跳过，提取失败后交由
 * 内置提取器或通用 Readability 兜底。
 */
class SelectorSiteExtractor(
    override val id: String,
    override val siteId: String,
    override val version: Int,
    override val priority: Int = DEFAULT_PRIORITY,
    matchRules: List<SiteExtractorMatch>,
    private val titleSelectors: List<String> = emptyList(),
    private val bylineSelectors: List<String> = emptyList(),
    private val publishedAtSelectors: List<String> = emptyList(),
    private val contentSelectors: List<String>,
    private val removeSelectors: List<String> = emptyList(),
    private val imageSourceAttributes: List<String> = emptyList(),
) : SiteExtractor {

    private val compiledMatches: List<CompiledMatch> = matchRules.mapNotNull { rule ->
        val hosts = rule.hosts
            .mapNotNull { ContentUtils.normalizeHost(it) }
            .distinct()
        if (hosts.isEmpty()) return@mapNotNull null
        // 正则编译失败时丢弃该条匹配规则，避免远程下发非法正则导致崩溃。
        val regex = rule.urlRegex
            ?.takeIf { it.isNotBlank() }
            ?.let { rawPattern -> runCatching { Regex(rawPattern) }.getOrNull() ?: return@mapNotNull null }
        CompiledMatch(hosts, regex)
    }

    override fun matches(url: String): Boolean {
        if (compiledMatches.isEmpty()) return false
        val host = ContentUtils.hostOf(url) ?: return false
        return compiledMatches.any { rule ->
            rule.hosts.any { ContentUtils.hostMatches(host, it) } &&
                (rule.regex == null || rule.regex.containsMatchIn(url))
        }
    }

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = Jsoup.parse(page.html, page.finalUrl).apply {
            outputSettings().prettyPrint(false)
        }
        // clone 后再执行 removeSelectors，避免破坏原 document 上的标题/元信息节点。
        val content = selectFirstElement(document, contentSelectors)?.clone() ?: return null
        for (selector in removeSelectors) {
            try {
                content.select(selector).remove()
            } catch (_: Exception) {
                // 单条 remove selector 语法非法时忽略，继续应用其余清理规则。
            }
        }
        if (content.html().isBlank()) return null
        if (content.text().isBlank() && content.select("img").isEmpty()) return null

        val title = selectFirstText(document, titleSelectors)
            ?: selectMetaContent(document, "meta[property='og:title']")
            ?: selectMetaContent(document, "meta[name='twitter:title']")
            ?: selectFirstText(document, listOf("h1"))
            ?: ContentUtils.collapseWhitespace(document.title()).takeIf { it.isNotBlank() }
            ?: return null
        val byline = selectFirstText(document, bylineSelectors)
            ?: selectMetaContent(document, "meta[name='author']")
        val publishedAt = selectFirstText(document, publishedAtSelectors)
            ?: selectMetaContent(document, "meta[property='article:published_time']")
            ?: selectMetaContent(document, "meta[name='publishdate']")
            ?: selectMetaContent(document, "meta[name='pubdate']")
        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = byline,
            publishedAt = publishedAt?.let { ContentUtils.extractDateText(it) ?: it },
            imageSourceAttributes = imageSourceAttributes,
        )
    }

    private fun selectFirstElement(document: Document, selectors: List<String>): Element? =
        selectors.asSequence()
            .mapNotNull { selector -> runCatching { document.selectFirst(selector) }.getOrNull() }
            .firstOrNull()

    private fun selectFirstText(document: Document, selectors: List<String>): String? {
        for (selector in selectors) {
            val text = runCatching { document.selectFirst(selector)?.text() }.getOrNull()
                ?.let(ContentUtils::collapseWhitespace)
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    private fun selectMetaContent(document: Document, selector: String): String? =
        runCatching { document.selectFirst(selector)?.attr("content") }.getOrNull()
            ?.let(ContentUtils::collapseWhitespace)
            ?.takeIf { it.isNotBlank() }

    private data class CompiledMatch(
        val hosts: List<String>,
        val regex: Regex?,
    )

    companion object {
        /** 远程热更新规则默认优先级，高于内置站点规则以便线上热修。 */
        const val DEFAULT_PRIORITY = 1_000
    }
}
