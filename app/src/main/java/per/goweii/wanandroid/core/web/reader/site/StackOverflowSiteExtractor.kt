package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils
import org.jsoup.nodes.Element

/**
 * Stack Overflow / Stack Exchange 编程问答专属阅读提取器（优先级 90）。
 *
 * 提取问题正文并附带采纳回答或最高票回答，剔除投票/编辑/分享工具栏噪声。
 */
class StackOverflowSiteExtractor : SiteExtractor {
    override val id: String = "stackoverflow"
    override val version: Int = 1
    override val siteId: String = "stackoverflow"
    override val priority: Int = 90
    
    override fun matches(url: String): Boolean {
        val host = ContentUtils.hostOf(url)
        return SUPPORTED_HOSTS.any { ContentUtils.hostMatches(host, it) }
    }
    
    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val questionBody = ExtractorSupport.content(
            document,
            "#question .js-post-body",
            "#question .s-prose",
            ".question .js-post-body",
        ) ?: return null
        ExtractorSupport.clean(questionBody, ".js-post-menu", ".post-taglist", ".comments")
        
        val title = ExtractorSupport.title(document, "h1 a.question-hyperlink", "h1")
        if (title.isBlank() || questionBody.text().isBlank()) return null
        
        val answerEl = document.selectFirst("#answers .accepted-answer")
            ?: document.selectFirst("#answers .answer")
        val answerBody = answerEl?.selectFirst(".js-post-body, .s-prose")?.clone()
        val answerAuthor = answerEl?.selectFirst(".user-details a")?.text()?.trim().orEmpty()
        val isAccepted = answerEl?.hasClass("accepted-answer") == true
        
        val finalHtml = buildString {
            append(questionBody.html())
            if (answerBody != null && answerBody.text().isNotBlank()) {
                ExtractorSupport.clean(answerBody, ".js-post-menu", ".comments")
                append("<hr/><h3>")
                append(if (isAccepted) "已采纳回答" else "高赞回答")
                if (answerAuthor.isNotEmpty()) {
                    append(" · ")
                    append(Element("span").text(answerAuthor).html())
                }
                append("</h3>")
                append(answerBody.html())
            }
        }
        
        val publishedAt = document.selectFirst("time[itemprop='dateCreated']")
            ?.attr("datetime")
            ?.let { ContentUtils.extractDateText(it) ?: it }
            ?: ExtractorSupport.publishedAt(document, "time")
        
        return ExtractedArticle(
            title = title,
            contentHtml = finalHtml,
            byline = ExtractorSupport.byline(document, "#question .user-details a"),
            publishedAt = publishedAt,
        )
    }
    
    private companion object {
        val SUPPORTED_HOSTS = listOf(
            "stackoverflow.com",
            "stackexchange.com",
            "serverfault.com",
            "superuser.com",
            "askubuntu.com",
        )
    }
}
