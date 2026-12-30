package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils
import org.jsoup.nodes.Element

/**
 * LINUX DO（Discourse 社区）专属阅读提取器（匹配 `linux.do`，优先级 90）。
 *
 * 兼容 Discourse 静态爬虫视图 `#main-outlet .crawler-post` 与标准前端视图 `.topic-post .cooked`；
 * 提取主帖正文并在下方附上精选回复。
 */
class DiscourseSiteExtractor : SiteExtractor {
    override val id: String = "linuxdo"
    override val version: Int = 1
    override val siteId: String = "linuxdo"
    override val priority: Int = 90

    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "linux.do")

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val title = ExtractorSupport.title(
            document,
            "h1 a.fancy-title",
            ".topic-title h1",
            "#topic-title h1",
            "h1",
        ).removeSuffix(" - LINUX DO").trim()
        if (title.isBlank()) return null

        val posts = document.select(".topic-post .cooked, .crawler-post .post, article .cooked")
        val opPost = posts.firstOrNull()?.clone() ?: ExtractorSupport.content(document, ".cooked", "article") ?: return null
        cleanDiscoursePost(opPost)
        if (opPost.text().isBlank()) return null

        val replies = posts.drop(1).take(MAX_REPLIES).mapNotNull { postEl ->
            val cloned = postEl.clone()
            cleanDiscoursePost(cloned)
            if (cloned.text().isBlank()) return@mapNotNull null
            val container = postEl.closest(".topic-post, .crawler-post, article")
            val author = container?.selectFirst(".creator a, .names .first a, span[itemprop='author'] span[itemprop='name']")
                ?.text()?.trim().orEmpty()
            ReplyEntry(author = author, bodyHtml = cloned.html())
        }

        val combinedHtml = buildString {
            append(opPost.html())
            if (replies.isNotEmpty()) {
                append("<hr/><h3>精选回复</h3>")
                replies.forEach { reply ->
                    append("<div>")
                    if (reply.author.isNotEmpty()) {
                        append("<p><strong>")
                        append(Element("span").text(reply.author).html())
                        append("</strong></p>")
                    }
                    append(reply.bodyHtml)
                    append("</div><hr/>")
                }
            }
        }

        return ExtractedArticle(
            title = title,
            contentHtml = combinedHtml,
            byline = ExtractorSupport.byline(
                document,
                ".topic-post .names .first a",
                ".crawler-post .creator a",
                "span[itemprop='author'] span[itemprop='name']",
            ),
            publishedAt = ExtractorSupport.publishedAt(
                document,
                ".topic-post .post-date time",
                ".crawler-post .crawler-post-meta time",
                "time",
            ),
        )
    }

    private fun cleanDiscoursePost(element: Element) {
        ExtractorSupport.clean(
            element,
            ".meta",
            ".lightbox-wrapper .meta",
            ".copy-codeblock",
            ".discourse-reactions-actions",
            ".post-controls",
            ".topic-map",
            "button",
        )
    }

    private data class ReplyEntry(
        val author: String,
        val bodyHtml: String,
    )

    private companion object {
        const val MAX_REPLIES = 6
    }
}
