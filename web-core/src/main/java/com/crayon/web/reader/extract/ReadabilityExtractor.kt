package com.crayon.web.reader.extract

import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils
import java.util.Locale
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * 通用正文兜底提取器：基于 Jsoup 文本密度、链接密度与块级语义结构评分，
 * 不依赖业务站点规则或 WebView。
 */
class ReadabilityExtractor : ArticleExtractor {
    override val id: String = "readability"
    override val version: Int = 1

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = Jsoup.parse(page.html, page.finalUrl)
        document.outputSettings().prettyPrint(false)
        val title = extractTitle(document)
        val byline = extractMeta(document, "meta[name=author]", "meta[property=article:author]")
            ?: extractElementText(document.selectFirst(".byline, .author, .article-author"))
        val publishedAt = extractPublishedAt(document)

        removeDocumentNoise(document)
        val candidate = findMainCandidate(document) ?: return null
        val text = ContentUtils.collapseWhitespace(candidate.text())
        if (text.length < MIN_ARTICLE_TEXT_LENGTH) return null
        if (title.isBlank()) return null

        return ExtractedArticle(
            title = title,
            contentHtml = candidate.html(),
            byline = byline,
            publishedAt = publishedAt,
        )
    }

    private fun extractTitle(document: Document): String =
        firstNonBlank(
            document.selectFirst("meta[property='og:title']")?.attr("content"),
            document.selectFirst("meta[name='twitter:title']")?.attr("content"),
            document.selectFirst("h1")?.text(),
            document.title(),
        ).orEmpty()

    private fun extractMeta(document: Document, vararg selectors: String): String? =
        selectors.firstNotNullOfOrNull { selector ->
            document.selectFirst(selector)?.attr("content")?.takeIf { it.isNotBlank() }
        }?.let(ContentUtils::collapseWhitespace)

    private fun extractPublishedAt(document: Document): String? = firstNonBlank(
        extractMeta(
            document,
            "meta[property='article:published_time']",
            "meta[name='pubdate']",
            "meta[name='publishdate']",
        ),
        document.selectFirst("time[datetime]")?.attr("datetime"),
        document.selectFirst(".publish-time, .published-at, .date")?.text(),
    )

    private fun removeDocumentNoise(document: Document) {
        document.select(
            "script, style, noscript, template, iframe, object, embed, form, nav, footer, " +
                "aside, [hidden], [aria-hidden=true]",
        ).remove()
        // 保护 <pre> 内的代码高亮节点（如 hljs-comment），避免被 comment 类名噪声规则误删。
        document.select(
            "[class*=comment], [id*=comment], [class*=recommend], [id*=recommend], " +
                "[class*=related], [class*=share], [class*=breadcrumb], [class*=pagination], " +
                "[class*=advert], [id*=advert], [class*=sidebar]",
        ).filter { element -> element.parents().none { it.tagName() == "pre" } }
            .forEach { it.remove() }
    }

    private fun findMainCandidate(document: Document): Element? {
        val candidates = linkedSetOf<Element>()
        document.select(
            "article, main, [role=main], .article-content, .post-content, .entry-content, " +
                ".article-body, .markdown-body, .rich_media_content, #js_content, #content, .content",
        ).forEach { candidates.add(it) }
        if (candidates.isEmpty()) {
            document.select("div, section").forEach { element ->
                if (element.selectFirst("p, pre, blockquote") != null) candidates.add(element)
            }
        }

        val bestCandidate = candidates.asSequence()
            .filter { it.parent() != null }
            .map { it to scoreCandidate(it) }
            .filter { it.second > 0.0 }
            .maxByOrNull { it.second }
            ?.first
        if (bestCandidate != null) return bestCandidate

        // 兜底：无明显语义容器时，去噪后的 body 仍是最后可用候选。
        val body = document.body()
        return body.takeIf { ContentUtils.collapseWhitespace(it.text()).length >= MIN_ARTICLE_TEXT_LENGTH }
    }

    /** 综合段落有效字数、链接密度惩罚、代码/标题/图表结构加分与噪声惩罚计算候选容器得分。 */
    private fun scoreCandidate(element: Element): Double {
        val text = ContentUtils.collapseWhitespace(element.text())
        if (text.length < MIN_ARTICLE_TEXT_LENGTH) return 0.0

        val linkTextLength = element.select("a").sumOf { ContentUtils.collapseWhitespace(it.text()).length }
        val linkDensity = linkTextLength.toDouble() / text.length.coerceAtLeast(1)
        if (linkDensity > MAX_CANDIDATE_LINK_DENSITY) return 0.0

        val paragraphScore = element.select("p").sumOf { paragraph ->
            paragraph.text().trim().length.coerceAtMost(400).toDouble()
        }
        val structureScore = element.select("pre").size * 90.0 +
            element.select("h2, h3, h4").size * 15.0 +
            element.select("img").size * 8.0 +
            element.select("table").size * 20.0
        val semanticBonus = when {
            element.tagName() == "article" -> 120.0
            element.tagName() == "main" -> 90.0
            element.attr("role") == "main" -> 90.0
            else -> 0.0
        }
        val noisePenalty = if (looksLikeNoise(element)) 250.0 else 0.0
        return paragraphScore * (1.0 - linkDensity) + structureScore + semanticBonus - noisePenalty
    }

    private fun looksLikeNoise(element: Element): Boolean {
        val classAndId = (element.className() + " " + element.id()).lowercase(Locale.ROOT)
        return NOISE_MARKERS.any { classAndId.contains(it) }
    }

    private fun extractElementText(element: Element?): String? =
        element?.text()?.takeIf { it.isNotBlank() }?.let(ContentUtils::collapseWhitespace)

    private fun firstNonBlank(vararg values: String?): String? =
        values.asSequence().mapNotNull { it?.trim() }.firstOrNull { it.isNotBlank() }

    private companion object {
        const val MIN_ARTICLE_TEXT_LENGTH = 200
        const val MAX_CANDIDATE_LINK_DENSITY = 0.8

        val NOISE_MARKERS = listOf(
            "comment",
            "sidebar",
            "recommend",
            "related",
            "footer",
            "header",
            "breadcrumb",
            "menu",
            "share",
        )
    }
}
