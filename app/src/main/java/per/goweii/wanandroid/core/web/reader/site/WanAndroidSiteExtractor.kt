package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.reader.quality.ReaderQualityConfig
import com.crayon.web.util.ContentUtils

/**
 * WanAndroid 官方文章页内置提取器（匹配 `wanandroid.com` 下 `/blog/show/{id}`，优先级 100）。
 *
 * 官方页面结构和其它站点不同：正文在 `#show`，标题、作者、日期在 `#blogDetail .blog_header` 内；
 * 上一篇/下一篇导航是独立的 `.up_down_tab`，不能再包进正文。技术周刊等页面本身就可能是只有几行的
 * 链接摘要，因此提取器提供更低的正文长度门槛和更宽松的链接密度，避免被通用质量门槛误拒。
 */
class WanAndroidSiteExtractor : SiteExtractor {
    override val id: String = "wanandroid"
    override val version: Int = 1
    override val siteId: String = "wanandroid"
    override val priority: Int = 100
    
    override val qualityConfig: ReaderQualityConfig = ReaderQualityConfig(
        // 空周刊页面可能只有“本周技术文章”和投递入口等模板内容（约 20 字）。
        minTextLength = 20,
        maxLinkDensity = 0.9f,
    )
    
    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "wanandroid.com") &&
                url.contains("/blog/show/")
    
    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(document, "#show")
            ?.let {
                ExtractorSupport.clean(
                    it,
                    ".up_down_tab",
                    ".hide-article-box",
                    ".article-copyright",
                    ".recommend-box",
                    ".comment-list",
                )
            }
            ?: return null
        if (content.text().isBlank()) return null
        
        return ExtractedArticle(
            title = ExtractorSupport.title(document, ".blog_title", "h1.blog_title", "h1"),
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(
                document,
                ".blog_note a",
                ".blog_note > span:first-child",
            ),
            publishedAt = ExtractorSupport.publishedAt(
                document,
                ".blog_note > span:nth-child(2)",
            ),
        )
    }
}
