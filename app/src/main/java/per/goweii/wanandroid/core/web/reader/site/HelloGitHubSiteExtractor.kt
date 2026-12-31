package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.nodes.Element

/**
 * HelloGitHub 开源项目详情与文章专属阅读提取器（匹配 `hellogithub.com`，优先级 90）。
 *
 * 优先解析 Next.js `__NEXT_DATA__` 中的结构化开源项目元数据与推荐评语，
 * 同时兼容 `.markdown-body` / `article` / `main` 正文 DOM 提取。
 */
class HelloGitHubSiteExtractor : SiteExtractor {
    override val id: String = "hellogithub"
    override val version: Int = 1
    override val siteId: String = "hellogithub"
    override val priority: Int = 90
    
    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "hellogithub.com")
    
    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        
        extractFromNextData(document)?.let { return it }
        
        val content = ExtractorSupport.content(
            document,
            ".markdown-body",
            "article",
            "main",
        ) ?: return null
        ExtractorSupport.clean(content, "header", "nav", "footer", "aside", "button", ".comment")
        val title = ExtractorSupport.title(document, "h1")
        if (title.isBlank() || content.text().isBlank()) return null
        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(document, ".author", "meta[name='author']"),
            publishedAt = ExtractorSupport.publishedAt(document, "time"),
        )
    }
    
    private fun extractFromNextData(document: org.jsoup.nodes.Document): ExtractedArticle? {
        val scriptJson =
            document.selectFirst("script#__NEXT_DATA__")?.data()?.takeIf(String::isNotBlank)
                ?: return null
        val root = runCatching { JSON.parseToJsonElement(scriptJson).jsonObject }.getOrNull()
            ?: return null
        val pageProps = root["props"]?.jsonObject?.get("pageProps")?.jsonObject ?: return null
        val repo = pageProps["repo"]?.jsonObject ?: return null
        
        val fullName = repo.str("full_name") ?: repo.str("name") ?: return null
        val summary = repo.str("summary").orEmpty()
        val description = repo.str("description").orEmpty()
        val lang = repo.str("primary_lang").orEmpty()
        val stars = repo.str("stars_str") ?: repo.str("stars").orEmpty()
        val license = repo.str("license").orEmpty()
        val repoUrl = repo.str("url").orEmpty()
        val homepage = repo.str("homepage").orEmpty()
        
        val html = buildString {
            if (summary.isNotEmpty()) {
                append("<p>")
                append(Element("span").text(summary).html())
                append("</p>")
            }
            if (description.isNotEmpty() && description != summary) {
                append("<blockquote><p>")
                append(Element("span").text(description).html())
                append("</p></blockquote>")
            }
            val metaItems = buildList {
                if (lang.isNotEmpty()) add("编程语言：$lang")
                if (stars.isNotEmpty()) add("Stars：$stars")
                if (license.isNotEmpty()) add("开源协议：$license")
            }
            if (metaItems.isNotEmpty()) {
                append("<ul>")
                metaItems.forEach { item ->
                    append("<li>")
                    append(Element("span").text(item).html())
                    append("</li>")
                }
                append("</ul>")
            }
            if (repoUrl.isNotEmpty()) {
                append("<p>项目地址：<a href=\"")
                append(repoUrl)
                append("\">")
                append(Element("span").text(repoUrl).html())
                append("</a></p>")
            }
            if (homepage.isNotEmpty() && homepage != repoUrl) {
                append("<p>官网地址：<a href=\"")
                append(homepage)
                append("\">")
                append(Element("span").text(homepage).html())
                append("</a></p>")
            }
        }
        if (html.isBlank()) return null
        
        return ExtractedArticle(
            title = fullName,
            contentHtml = html,
            byline = repo.str("author") ?: "HelloGitHub",
            publishedAt = repo.str("publish_at")?.let { ContentUtils.extractDateText(it) ?: it },
        )
    }
    
    private fun JsonObject.str(key: String): String? =
        runCatching { get(key)?.jsonPrimitive?.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }
            .getOrNull()
    
    private companion object {
        val JSON = Json { ignoreUnknownKeys = true; isLenient = true }
    }
}
