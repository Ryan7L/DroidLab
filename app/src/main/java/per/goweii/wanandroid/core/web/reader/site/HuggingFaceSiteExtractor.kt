package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils

/**
 * Hugging Face 模型卡 / 数据集 / 论文页专属阅读提取器（匹配 `huggingface.co`，优先级 90）。
 */
class HuggingFaceSiteExtractor : SiteExtractor {
    override val id: String = "huggingface"
    override val version: Int = 1
    override val siteId: String = "huggingface"
    override val priority: Int = 90

    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "huggingface.co")

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(
            document,
            ".model-card-content",
            ".prose",
            "article",
        ) ?: return null
        ExtractorSupport.clean(
            content,
            "button",
            ".header-link",
            "nav",
            "aside",
        )
        val title = ExtractorSupport.title(document, "h1", "header h1")
            .removeSuffix(" · Hugging Face")
            .trim()
        if (title.isBlank() || content.text().isBlank()) return null
        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(document, "h1 a[href^='/']", "meta[name='author']"),
            publishedAt = ExtractorSupport.publishedAt(document, "time"),
        )
    }
}
