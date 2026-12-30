package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils

/**
 * 少数派文章专属阅读提取器（匹配 `sspai.com`，优先级 90）。
 *
 * 兼容少数派新版 `.content.wangEditor-txt`、`.article__main__content` 与专栏长文 `.normal-article`。
 */
class SspaiSiteExtractor : SiteExtractor {
    override val id: String = "sspai"
    override val version: Int = 1
    override val siteId: String = "sspai"
    override val priority: Int = 90

    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "sspai.com")

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(
            document,
            ".content.wangEditor-txt",
            ".article__main__content",
            ".article-body .content",
            ".normal-article",
            "article",
        ) ?: return null

        ExtractorSupport.clean(
            content,
            ".ss-app-card-download",
            ".article-ad",
            ".advertisement",
            ".paywall-guide",
            ".comment-box",
            ".related-articles",
            "button",
        )

        val title = ExtractorSupport.title(
            document,
            ".article-title",
            "h1.title",
            "h1",
        ).removeSuffix(" - 少数派").trim()
        if (title.isBlank() || content.text().isBlank()) return null

        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(
                document,
                ".author-info .nickname",
                ".author-box .nickname",
                ".author .name",
                ".author-name",
            ),
            publishedAt = ExtractorSupport.publishedAt(
                document,
                ".timer",
                ".article-info time",
                "time",
            ),
        )
    }
}
