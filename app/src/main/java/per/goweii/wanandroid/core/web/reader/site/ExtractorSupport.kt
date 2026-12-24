package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.util.ContentUtils
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * 内置站点提取器共享的 Jsoup 解析、元信息回退与 DOM 噪声清理辅助方法。
 */
internal object ExtractorSupport {

    /** 解析 HTML 文档并关闭 prettyPrint，保留 `<pre>`/`<code>` 内的原始缩进与换行。 */
    fun parse(html: String, url: String): Document = Jsoup.parse(html, url).apply {
        outputSettings().prettyPrint(false)
    }

    /** 按「自定义选择器 -> `og:title` -> `<title>`」顺序提取首个非空标题。 */
    fun title(document: Document, vararg selectors: String): String {
        val candidates = mutableListOf<String?>()
        selectors.forEach { selector -> candidates += document.selectFirst(selector)?.text() }
        candidates += metaContent(document, "meta[property='og:title']")
        candidates += document.title()
        return firstNonBlankOrNull(*candidates.toTypedArray()).orEmpty()
    }

    /** 按「自定义选择器 -> `meta[name=author]`」顺序提取作者/公众号名称。 */
    fun byline(document: Document, vararg selectors: String): String? {
        val candidates = mutableListOf<String?>()
        selectors.forEach { selector -> candidates += document.selectFirst(selector)?.text() }
        candidates += metaContent(document, "meta[name='author']")
        return firstNonBlankOrNull(*candidates.toTypedArray())
    }

    /** 按「自定义选择器 -> 常见发布时间 meta 标签」顺序提取发布日期，优先规范化其中的日期子串。 */
    fun publishedAt(document: Document, vararg selectors: String): String? {
        val candidates = mutableListOf<String?>()
        selectors.forEach { selector -> candidates += document.selectFirst(selector)?.text() }
        candidates += metaContent(document, "meta[property='article:published_time']")
        candidates += metaContent(document, "meta[name='publishdate']")
        candidates += metaContent(document, "meta[name='pubdate']")
        return firstNonBlankOrNull(*candidates.toTypedArray())
            ?.let { ContentUtils.extractDateText(it) ?: it }
    }

    /** 返回首个命中的正文容器的深拷贝，避免后续 [clean] 破坏原始文档结构。 */
    fun content(document: Document, vararg selectors: String): Element? =
        selectors.firstNotNullOfOrNull { document.selectFirst(it) }?.clone()

    /** 移除站点噪声选择器节点及隐藏元素（`[hidden]` / `[aria-hidden=true]`）。 */
    fun clean(element: Element, vararg noiseSelectors: String): Element = element.apply {
        noiseSelectors.forEach { selector -> select(selector).remove() }
        select("[hidden], [aria-hidden=true]").remove()
    }

    private fun metaContent(document: Document, selector: String): String? =
        document.selectFirst(selector)?.attr("content")?.takeIf { it.isNotBlank() }

    private fun firstNonBlankOrNull(vararg values: String?): String? =
        values.asSequence()
            .mapNotNull { it?.takeIf(String::isNotBlank) }
            .map(ContentUtils::collapseWhitespace)
            .firstOrNull()
}
