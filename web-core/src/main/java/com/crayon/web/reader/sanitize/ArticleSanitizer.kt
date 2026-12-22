package com.crayon.web.reader.sanitize

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.safety.Safelist

/**
 * 正文 HTML 白名单清洗器：移除所有非阅读语义标签、事件属性与危险协议，确保内容可安全进入 ReaderWebView。
 */
class ArticleSanitizer {

    /**
     * 按 [SAFELIST] 清洗 [html]，并剔除无 `src` 的失效图片和空锚点 `href`；
     * 输入或输出超过字符上限时返回空串。
     */
    fun sanitize(html: String, baseUri: String): String {
        if (html.length > MAX_INPUT_CHARS) return ""
        // 必须关闭 prettyPrint，避免破坏 <pre><code> 中的缩进与换行。
        val outputSettings = Document.OutputSettings()
            .prettyPrint(false)
            .charset(Charsets.UTF_8)
        val cleaned = Jsoup.clean(html, baseUri, SAFELIST, outputSettings)
        if (cleaned.isBlank() || cleaned.length > MAX_OUTPUT_CHARS) return ""

        val document = Jsoup.parseBodyFragment(cleaned, baseUri)
        document.outputSettings().prettyPrint(false)
        document.select("img:not([src])").remove()
        document.select("a[href=''], a[href='#']").removeAttr("href")
        return document.body().html()
    }

    companion object {
        /** 清洗规则版本号；白名单调整时递增以触发旧正文缓存失效。 */
        const val VERSION = 1
        const val MAX_INPUT_CHARS = 2_000_000
        const val MAX_OUTPUT_CHARS = 1_500_000

        private val SAFELIST = Safelist()
            .addTags(
                "a", "article", "b", "blockquote", "br", "caption", "code", "del", "div", "em",
                "figcaption", "figure", "h1", "h2", "h3", "h4", "h5", "h6", "hr", "i", "img",
                "ins", "li", "ol", "p", "pre", "s", "section", "span", "strong", "sub", "sup",
                "table", "tbody", "td", "tfoot", "th", "thead", "tr", "u", "ul",
            )
            .addAttributes("code", "data-lang")
            .addAttributes("img", "src", "alt")
            .addAttributes("a", "href", "title")
            .addAttributes("td", "colspan", "rowspan")
            .addAttributes("th", "colspan", "rowspan")
            .addProtocols("img", "src", "http", "https")
            .addProtocols("a", "href", "http", "https", "mailto", "tel")
            .preserveRelativeLinks(false)
    }
}
