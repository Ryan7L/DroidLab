package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils

/**
 * FreeBuf 网络安全文章专属阅读提取器（匹配 `freebuf.com`，优先级 90）。
 *
 * 兼容 FreeBuf 文章详情页 `.content-detail`、`#contenttxt` 与富文本 `.articlecontent`。
 */
class FreeBufSiteExtractor : SiteExtractor {
    override val id: String = "freebuf"
    override val version: Int = 1
    override val siteId: String = "freebuf"
    override val priority: Int = 90

    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "freebuf.com")

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(
            document,
            ".content-detail",
            "#contenttxt",
            ".articlecontent",
            ".rich-text",
            "article .content",
        ) ?: return null

        ExtractorSupport.clean(
            content,
            ".article-ad",
            ".ad-container",
            ".copyright-box",
            ".reward-box",
            ".share-box",
            ".related-article",
            "button",
        )

        val title = ExtractorSupport.title(
            document,
            ".title-span",
            "h1.article-title",
            ".article-header h1",
            "h1",
        ).removeSuffix(" - FreeBuf网络安全行业门户").trim()
        if (title.isBlank() || content.text().isBlank()) return null

        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(
                document,
                ".author-info .author-name",
                ".article-info .author",
                ".author-name",
            ),
            publishedAt = ExtractorSupport.publishedAt(
                document,
                ".article-info .date",
                ".publish-time",
                "time",
            ),
        )
    }
}
