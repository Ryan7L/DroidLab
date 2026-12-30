package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils

/**
 * AIHot 资讯页专属阅读提取器（匹配 `aihot.news`，优先级 90）。
 *
 * 提取正文与 AI 摘要卡片内容，过滤侧边栏推荐与导航噪声。
 */
class AiHotSiteExtractor : SiteExtractor {
    override val id: String = "aihot"
    override val version: Int = 1
    override val siteId: String = "aihot"
    override val priority: Int = 90

    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "aihot.news")

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(
            document,
            "article .prose",
            ".article-content",
            ".news-content",
            ".markdown-body",
            "article",
            "main",
        ) ?: return null

        ExtractorSupport.clean(
            content,
            "nav",
            "aside",
            "footer",
            ".share-buttons",
            ".related-news",
            ".ad-banner",
            "button",
        )

        val title = ExtractorSupport.title(document, "article h1", "main h1", "h1")
        if (title.isBlank() || content.text().isBlank()) return null

        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(document, ".author", ".source-name"),
            publishedAt = ExtractorSupport.publishedAt(document, "time", ".publish-time"),
        )
    }
}
