package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils

/**
 * 简书移动端 SSR 页面内置提取器（匹配 `jianshu.com` 及其子域，优先级 100）。
 *
 * 桌面 UA 当前只返回 SPA 空壳（article 节点无内容），因此抓取端固定使用移动 UA；
 * 正文内容位于 `.show-content-free`，图片懒加载属性为 `data-original-src`。
 */
class JianshuSiteExtractor : SiteExtractor {
    override val id: String = "jianshu"
    override val version: Int = 1
    override val siteId: String = "jianshu"
    override val priority: Int = 100

    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "jianshu.com")

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(
            document,
            "#note-show .show-content-free",
            ".show-content-free",
            ".show-content",
            ".note-content",
        )?.let {
            ExtractorSupport.clean(
                it,
                ".note-comment-above-ad-wrap",
                ".note-graceful-button",
                "#free-reward-panel",
                ".app-open",
                ".note-bottom",
                ".copyright",
                ".follow-detail",
            )
        } ?: return null

        val title = ExtractorSupport.title(document, "h1.title", ".article-title", "h1")
        if (title.isBlank() || content.text().isBlank()) return null
        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(
                document,
                ".article-info .nickname .oneline",
                ".article-info .nickname",
                ".article-info .user-content",
                ".author-name",
            ),
            publishedAt = ExtractorSupport.publishedAt(document, ".article-info .meta"),
        )
    }
}
