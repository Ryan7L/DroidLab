package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils
import org.jsoup.nodes.Element

/**
 * Hacker News 讨论帖（Ask HN / Show HN / 评论页）专属阅读提取器（匹配 `news.ycombinator.com`，优先级 90）。
 *
 * 提取 `.fatitem` 中的原帖链接或 `.toptext` 正文，并在下方整理前排高质量评论 `.comtr .commtext`。
 */
class HackerNewsSiteExtractor : SiteExtractor {
    override val id: String = "hackernews"
    override val version: Int = 1
    override val siteId: String = "hackernews"
    override val priority: Int = 90

    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "news.ycombinator.com")

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val fatItem = document.selectFirst("table.fatitem") ?: return null
        val titleLink = fatItem.selectFirst(".titleline > a") ?: fatItem.selectFirst("a.storylink")
        val title = titleLink?.text()?.trim().takeUnless { it.isNullOrBlank() }
            ?: ExtractorSupport.title(document, "title").removeSuffix(" | Hacker News").trim()
        if (title.isBlank()) return null

        val topText = fatItem.selectFirst(".toptext")?.clone()
        val externalHref = titleLink?.absUrl("href")?.takeIf { href ->
            href.startsWith("http") && !ContentUtils.hostMatches(ContentUtils.hostOf(href), "news.ycombinator.com")
        }

        val comments = document.select("tr.athing.comtr").take(MAX_COMMENTS).mapNotNull { row ->
            val commText = row.selectFirst(".commtext")?.clone() ?: return@mapNotNull null
            ExtractorSupport.clean(commText, ".reply")
            if (commText.text().isBlank()) return@mapNotNull null
            val author = row.selectFirst("a.hnuser")?.text()?.trim().orEmpty()
            CommentEntry(author = author, bodyHtml = commText.html())
        }

        val combinedHtml = buildString {
            if (!externalHref.isNullOrBlank()) {
                val safeHref = Element("a").attr("href", externalHref).text(externalHref).outerHtml()
                append("<blockquote><p>原文链接：")
                append(safeHref)
                append("</p></blockquote>")
            }
            if (topText != null && topText.text().isNotBlank()) {
                append(topText.html())
            }
            if (comments.isNotEmpty()) {
                if (isNotEmpty()) append("<hr/>")
                append("<h3>热门讨论</h3>")
                comments.forEach { comment ->
                    append("<div>")
                    if (comment.author.isNotEmpty()) {
                        append("<p><strong>")
                        append(Element("span").text(comment.author).html())
                        append("</strong></p>")
                    }
                    append(comment.bodyHtml)
                    append("</div><hr/>")
                }
            }
        }

        if (combinedHtml.isBlank()) return null

        val publishedAt = fatItem.selectFirst("span.age")
            ?.attr("title")
            ?.substringBefore(" ")
            ?.let { ContentUtils.extractDateText(it) ?: it }
            ?: ExtractorSupport.publishedAt(document, "span.age")

        return ExtractedArticle(
            title = title,
            contentHtml = combinedHtml,
            byline = ExtractorSupport.byline(document, "table.fatitem a.hnuser"),
            publishedAt = publishedAt,
        )
    }

    private data class CommentEntry(
        val author: String,
        val bodyHtml: String,
    )

    private companion object {
        const val MAX_COMMENTS = 10
    }
}
