package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils
import org.jsoup.nodes.Element

/**
 * GitHub 仓库 README / Issue / Discussion 专属阅读提取器（匹配 `github.com`，优先级 90）。
 *
 * - 仓库页优先提取 `#readme article.markdown-body`，并在顶部补充仓库简介引用块；
 * - Issue / PR / Discussion 页提取主楼 `.comment-body.markdown-body`；
 * - 清理标题锚点 SVG、代码复制按钮等 GitHub 交互噪声。
 */
class GitHubSiteExtractor : SiteExtractor {
    override val id: String = "github"
    override val version: Int = 1
    override val siteId: String = "github"
    override val priority: Int = 90
    
    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "github.com")
    
    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(
            document,
            "#readme article.markdown-body",
            "article.markdown-body",
            ".comment-body.markdown-body",
            ".markdown-body",
        ) ?: return null
        
        ExtractorSupport.clean(
            content,
            "a.anchor",
            ".octicon-link",
            ".zeroclipboard-container",
            "clipboard-copy",
            ".snippet-clipboard-content button",
            ".markdown-heading a[aria-label^='Permalink']",
        )
        
        val title = ExtractorSupport.title(
            document,
            "bdi.js-issue-title",
            "strong[itemprop='name'] a",
            "h1",
        ).removePrefix("GitHub - ").trim()
        
        val description = document.selectFirst("p.f4.my-3")
            ?.text()
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !content.text().contains(it) }
        
        val finalHtml = buildString {
            if (!description.isNullOrEmpty()) {
                append("<blockquote><p>")
                append(Element("span").text(description).html())
                append("</p></blockquote>")
            }
            append(content.html())
        }
        
        if (title.isBlank() || content.text().isBlank()) return null
        return ExtractedArticle(
            title = title,
            contentHtml = finalHtml,
            byline = ExtractorSupport.byline(
                document,
                "span.author a",
                "a.author",
                "a[rel='author']",
            ),
            publishedAt = ExtractorSupport.publishedAt(document, "relative-time", "time"),
        )
    }
}
