package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils

/**
 * DEV Community 文章专属阅读提取器（匹配 `dev.to`，优先级 90）。
 */
class DevToSiteExtractor : SiteExtractor {
    override val id: String = "devto"
    override val version: Int = 1
    override val siteId: String = "devto"
    override val priority: Int = 90

    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "dev.to")

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(
            document,
            "#article-body",
            ".crayons-article__body",
            ".crayons-article__main",
            "article",
        ) ?: return null
        ExtractorSupport.clean(
            content,
            ".highlight__panel",
            ".js-code-highlight-action",
            ".ltag__user__followed",
            ".crayons-article__actions",
            "button",
        )
        val title = ExtractorSupport.title(document, ".crayons-article__header__meta h1", "h1")
        if (title.isBlank() || content.text().isBlank()) return null
        val publishedAt = document.selectFirst("time[datetime]")
            ?.attr("datetime")
            ?.let { ContentUtils.extractDateText(it) ?: it }
            ?: ExtractorSupport.publishedAt(document, "time")
        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(
                document,
                ".crayons-article__header__meta a.crayons-link",
                "a[rel='author']",
            ),
            publishedAt = publishedAt,
        )
    }
}
