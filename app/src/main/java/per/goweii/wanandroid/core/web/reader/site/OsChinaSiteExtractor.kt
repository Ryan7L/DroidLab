package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils

/**
 * 开源中国（OSChina）资讯与博客专属阅读提取器（匹配 `oschina.net`，优先级 90）。
 *
 * 兼容资讯详情页 `.article-detail .content` 与用户博客 `.blog-content` / `#articleContent`。
 */
class OsChinaSiteExtractor : SiteExtractor {
    override val id: String = "oschina"
    override val version: Int = 1
    override val siteId: String = "oschina"
    override val priority: Int = 90

    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "oschina.net")

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(
            document,
            ".article-detail .content",
            ".news-detail .content",
            ".blog-content",
            "#articleContent",
            ".detail-content",
            "article .content",
        ) ?: return null

        ExtractorSupport.clean(
            content,
            ".ad-wrap",
            ".ad-box",
            ".article-copyright",
            ".recommend-box",
            ".action-bar",
            ".code-copy-btn",
            "button",
        )

        val title = ExtractorSupport.title(
            document,
            "h1.article-box__title",
            ".article-detail h1",
            "h1.header",
            "h1",
        ).removeSuffix(" - OSCHINA - 中文开源技术交流社区").trim()
        if (title.isBlank() || content.text().isBlank()) return null

        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(
                document,
                ".article-box__meta a.user-name",
                ".author-info .name",
                ".user-name",
                ".author",
            ),
            publishedAt = ExtractorSupport.publishedAt(
                document,
                ".article-box__meta .item:last-child",
                ".publish-time",
                "time",
            ),
        )
    }
}
