package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SelectorSiteExtractor
import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.reader.quality.ReaderQualityConfig
import java.net.URI

/** 问答页只提取题干，回答由接口单独加载，避免把网页评论区重复渲染。 */
internal object WanQuestionSiteExtractor : SiteExtractor {
    override val id = "wanandroid-question"
    override val siteId = id
    override val version = 1
    
    // 通用域名选择器只产出文章，不能覆盖已识别的问答结构。
    override val priority = SelectorSiteExtractor.DEFAULT_PRIORITY + 1
    override val qualityConfig =
        ReaderQualityConfig(minTextLength = 1, maxLinkDensity = 1f, minBlockCount = 0)
    
    private val path = Regex("/wenda/show/([0-9]+)/?")
    private val hosts = setOf("wanandroid.com", "www.wanandroid.com")
    
    fun questionId(url: String): Int? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (uri.host?.lowercase() !in hosts) return null
        if (!uri.scheme.equals("http", true) && !uri.scheme.equals("https", true)) return null
        return path.matchEntire(uri.rawPath.orEmpty())?.groupValues?.get(1)?.toIntOrNull()
            ?.takeIf { it > 0 }
    }
    
    override fun matches(url: String) = questionId(url) != null
    
    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val body = ExtractorSupport.content(
            document,
            "#blogDetail #show #wenda_md_container",
            "#blogDetail #show"
        )
            ?: return null
        // 页面同时有同名编辑器节点，始终限定在 #show 内。
        body.select("a").filter { it.text().startsWith("自助提问入口") }.forEach { it.remove() }
        return ExtractedArticle(
            title = ExtractorSupport.title(document, "#blogDetail .blog_title"),
            contentHtml = body.html(),
            byline = ExtractorSupport.byline(document, "#blogDetail .blog_note span:first-child"),
            publishedAt = ExtractorSupport.publishedAt(
                document,
                "#blogDetail .blog_note span:nth-child(2)"
            ),
        )
    }
}
