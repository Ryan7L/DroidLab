package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils

/**
 * 稀土掘金文章内置提取器（匹配 `juejin.cn` 及其子域，优先级 90）。
 * 定位 `.article-content` / `.markdown-body` 正文并剔除侧栏、作者卡片、推荐与评论区块。
 */
class JuejinSiteExtractor : SiteExtractor {
    override val id: String = "juejin"
    override val version: Int = 1
    override val siteId: String = "juejin"
    override val priority: Int = 90
    
    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "juejin.cn")
    
    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(
            document,
            ".article-content",
            ".markdown-body",
            ".article-viewer",
            "article",
        ) ?: return null
        ExtractorSupport.clean(
            content,
            ".article-sidebar",
            ".article-end",
            ".recommend",
            ".comment",
            ".author-block",
            ".follow-btn",
            ".article-toolbar",
        )
        val title = ExtractorSupport.title(
            document,
            "h1.article-title",
            "h1",
            ".article-title",
        )
        if (title.isBlank() || content.text().isBlank()) return null
        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(
                document,
                ".author-name",
                ".user-name",
                ".article-author",
            ),
            publishedAt = ExtractorSupport.publishedAt(document, "time", ".publish-time", ".time"),
        )
    }
}
