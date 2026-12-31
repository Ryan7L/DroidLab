package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils
import org.jsoup.nodes.Element

/**
 * V2EX 主题帖专属阅读提取器（匹配 `v2ex.com`，优先级 90）。
 *
 * 提取主题正文 `.topic_content`、全部 `.subtle` 附言区块，并在主题正文为空或较短时补充前排精选回复。
 */
class V2exSiteExtractor : SiteExtractor {
    override val id: String = "v2ex"
    override val version: Int = 1
    override val siteId: String = "v2ex"
    override val priority: Int = 90
    
    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "v2ex.com")
    
    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val title = ExtractorSupport.title(document, ".header h1", "h1")
        if (title.isBlank()) return null
        
        val topicContent = ExtractorSupport.content(
            document,
            ".topic_content",
            ".markdown_body",
        )
        val subtles = document.select(".subtle").mapNotNull { subtle ->
            val label = subtle.selectFirst(".fade")?.text()?.trim().orEmpty()
            val body = subtle.selectFirst(".topic_content")?.clone() ?: return@mapNotNull null
            label to body
        }
        
        val topReplies = document.select(".cell[id^=r_]").take(MAX_REPLIES).mapNotNull { cell ->
            val replyAuthor = cell.selectFirst("strong a.dark")?.text()?.trim().orEmpty()
            val replyBody = cell.selectFirst(".reply_content")?.clone() ?: return@mapNotNull null
            if (replyBody.text().isBlank()) return@mapNotNull null
            replyAuthor to replyBody
        }
        
        val combinedHtml = buildString {
            if (topicContent != null && topicContent.text().isNotBlank()) {
                append(topicContent.html())
            }
            subtles.forEach { entry ->
                append("<blockquote>")
                if (entry.first.isNotEmpty()) {
                    append("<p><strong>")
                    append(Element("span").text(entry.first).html())
                    append("</strong></p>")
                }
                append(entry.second.html())
                append("</blockquote>")
            }
            if (topReplies.isNotEmpty()) {
                append("<hr/><h3>精选回复</h3>")
                topReplies.forEach { entry ->
                    append("<div>")
                    if (entry.first.isNotEmpty()) {
                        append("<p><strong>")
                        append(Element("span").text(entry.first).html())
                        append("</strong></p>")
                    }
                    append(entry.second.html())
                    append("</div><hr/>")
                }
            }
        }
        
        if (combinedHtml.isBlank()) return null
        val publishedAt = document.selectFirst(".header small.gray span[title]")
            ?.attr("title")
            ?.let { ContentUtils.extractDateText(it) ?: it }
            ?: ExtractorSupport.publishedAt(document, ".header small.gray")
        
        return ExtractedArticle(
            title = title,
            contentHtml = combinedHtml,
            byline = ExtractorSupport.byline(document, ".header small.gray a", ".header .gray a"),
            publishedAt = publishedAt,
        )
    }
    
    private companion object {
        const val MAX_REPLIES = 8
    }
}
