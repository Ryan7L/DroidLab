package com.crayon.web.reader.normalize

import com.crayon.web.util.ContentUtils
import java.util.Locale
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Tag

/**
 * 将站点提取出的候选正文标准化为白名单清洗器可识别的统一结构。
 *
 * 必须在 [com.crayon.web.reader.sanitize.ArticleSanitizer] 之前执行：清洗阶段会移除站点 class
 * 与懒加载自定义属性，因此代码语言识别、代码块装饰清理与图片真实地址提升均须在此完成。
 */
class ArticleNormalizer {

    /**
     * 对候选正文 [html] 依次执行去噪、代码块标准化、图片地址解析、链接绝对化、重复标题剔除与空块清理。
     *
     * @param baseUrl 相对链接与图片路径的解析基准（通常为 `FetchedPage.finalUrl`）。
     * @param extraImageSourceAttributes 站点规则追加的懒加载属性名，优先级高于内置列表。
     */
    fun normalize(
        html: String,
        baseUrl: String,
        title: String,
        extraImageSourceAttributes: List<String> = emptyList(),
    ): String {
        val document = Jsoup.parse(html, baseUrl)
        document.outputSettings().prettyPrint(false)
        val body = document.body()

        removeNoise(document)
        normalizeCodeBlocks(body)
        normalizeImages(body, extraImageSourceAttributes)
        normalizeLinks(body)
        removeDuplicateTitle(body, title)
        removeEmptyBlocks(body)
        return body.html()
    }

    private fun removeNoise(document: Document) {
        // 提前移除非阅读元素，避免其干扰后续代码块纯文本提取或空块判断。
        document.select(
            "script, style, noscript, template, iframe, object, embed, form, button, input, select, " +
                "textarea, nav, aside, [hidden], [aria-hidden=true]",
        ).remove()
        // 代码块内的 hljs-comment 等语法高亮 span 不可被页面 comment 噪声选择器误删。
        document.select(DOM_NOISE_SELECTOR)
            .filter { element -> element.parents().none { it.tagName() == "pre" } }
            .forEach { it.remove() }
    }

    /** 剥离站点自带行号/复制按钮，重建为纯净的 `<pre><code data-lang="...">纯文本</code></pre>`。 */
    private fun normalizeCodeBlocks(root: Element) {
        for (pre in root.select("pre")) {
            if (pre.parent() == null) continue
            removeCodeChrome(pre)
            val existingCode = pre.selectFirst("code")
            val language = detectLanguage(pre, existingCode)
            val rawCode = existingCode?.wholeText() ?: pre.wholeText()
            val code = cleanCodeText(rawCode)
            if (code.isBlank()) {
                pre.remove()
                continue
            }

            val codeElement = Element(Tag.valueOf("code"), "")
            language?.let { codeElement.attr("data-lang", it) }
            codeElement.appendChild(TextNode(code))
            pre.empty()
            pre.appendChild(codeElement)
        }
    }

    private fun removeCodeChrome(pre: Element) {
        pre.select("*")
            .asSequence()
            .filter { it !== pre && it.parent() != null }
            .filter { isCodeChrome(it) }
            .forEach { it.remove() }
    }

    private fun isCodeChrome(element: Element): Boolean {
        if (element.tagName() == "code") return false
        val tokens = (element.className() + " " + element.id()).lowercase(Locale.ROOT)
        return tokens.isNotBlank() && CODE_CHROME_TOKENS.any { tokens.contains(it) }
    }

    private fun detectLanguage(pre: Element, code: Element?): String? {
        val candidates = listOfNotNull(pre, code)
        candidates.forEach { element ->
            element.attr("data-lang").takeIf { it.isNotBlank() }?.let { return normalizeLanguage(it) }
        }
        candidates.forEach { element ->
            element.className().let { classes ->
                LANGUAGE_CLASS_PATTERN.find(classes)?.groupValues?.getOrNull(1)?.let {
                    return normalizeLanguage(it)
                }
                BRUSH_PATTERN.find(classes)?.groupValues?.getOrNull(1)?.let {
                    return normalizeLanguage(it)
                }
            }
        }
        candidates.forEach { element ->
            element.attr("lang").takeIf { it.isNotBlank() }?.let { return normalizeLanguage(it) }
        }
        return null
    }

    private fun normalizeLanguage(rawLanguage: String): String {
        val language = rawLanguage.trim().lowercase(Locale.ROOT)
            .removePrefix("language-")
            .removePrefix("lang-")
            .substringBefore(' ')
            .substringBefore(';')
        return LANGUAGE_ALIASES[language] ?: language
    }

    private fun cleanCodeText(rawCode: String): String = rawCode
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace('\u00A0', ' ')
        .trim('\n')

    private fun normalizeImages(root: Element, extraImageSourceAttributes: List<String>) {
        val sourceAttributes = (extraImageSourceAttributes + IMAGE_SOURCE_ATTRIBUTES)
            .filter { IMAGE_ATTRIBUTE_NAME.matches(it) }
            .distinct()
        for (image in root.select("img")) {
            if (image.parent() == null) continue
            val imageUrl = resolveImageSource(image, sourceAttributes)
            if (imageUrl == null) {
                image.remove()
                continue
            }
            val alt = image.attr("alt")
            image.attributes().map { it.key }.toList()
                .filter { it != "alt" }
                .forEach { image.removeAttr(it) }
            image.attr("src", imageUrl)
            image.attr("alt", alt)
        }
    }

    private fun resolveImageSource(image: Element, sourceAttributes: List<String>): String? {
        for (attribute in sourceAttributes) {
            val rawUrl = image.attr(attribute).trim()
            if (rawUrl.isBlank() || rawUrl.startsWith("data:")) continue
            val absoluteUrl = image.absUrl(attribute).trim()
            if (ContentUtils.isHttpUrl(absoluteUrl)) return absoluteUrl
        }
        val srcset = image.attr("srcset").trim()
        val firstCandidate = srcset.split(',').firstOrNull()?.trim()?.substringBefore(' ')
        if (!firstCandidate.isNullOrBlank()) {
            val absoluteUrl = image.resolveRelativeUrl(firstCandidate)
            if (absoluteUrl != null && ContentUtils.isHttpUrl(absoluteUrl)) return absoluteUrl
        }
        return null
    }

    private fun Element.resolveRelativeUrl(rawUrl: String): String? {
        val syntheticImage = Element(Tag.valueOf("img"), baseUri()).attr("src", rawUrl)
        return syntheticImage.absUrl("src").takeIf { it.isNotBlank() }
    }

    private fun normalizeLinks(root: Element) {
        for (link in root.select("a")) {
            val rawHref = link.attr("href").trim()
            if (rawHref.isBlank()) continue
            val absoluteUrl = link.absUrl("href").trim()
            if (ContentUtils.isAllowedLinkUrl(absoluteUrl)) {
                link.attr("href", absoluteUrl)
            } else {
                link.removeAttr("href")
            }
        }
    }

    private fun removeDuplicateTitle(root: Element, title: String) {
        val expectedTitle = ContentUtils.collapseWhitespace(title)
        if (expectedTitle.isBlank()) return
        root.select("h1").forEach { heading ->
            if (ContentUtils.collapseWhitespace(heading.text()) == expectedTitle) {
                heading.remove()
            }
        }
        // 部分站点（如 CSDN 移动页）会在正文开头重复放入同名 H2；仅移除无前导正文内容的标题，防止误删小节标题。
        root.select("h2, h3, h4, h5, h6").forEach { heading ->
            if (ContentUtils.collapseWhitespace(heading.text()) != expectedTitle) return@forEach
            val hasLeadingContent = heading.previousElementSiblings().any { sibling ->
                sibling.selectFirst("img, video, audio, pre, table") != null ||
                    sibling.text().isNotBlank()
            }
            if (!hasLeadingContent) heading.remove()
        }
    }

    private fun removeEmptyBlocks(root: Element) {
        root.select("p, li, blockquote, figcaption").forEach { element ->
            if (element.select("img, pre, table, svg, video, audio").isEmpty() &&
                element.text().isBlank()
            ) {
                element.remove()
            }
        }
    }

    companion object {
        /** 标准化规则版本号；行为变化时递增以触发正文缓存失效。 */
        const val VERSION = 2

        private const val DOM_NOISE_SELECTOR =
            "[class*=recommend], [id*=recommend], [class*=related], [id*=related], " +
                "[class*=comment], [id*=comment], [class*=share], [id*=share], " +
                "[class*=sidebar], [class*=breadcrumb], [class*=pagination], " +
                "[class*=advert], [id*=advert], [class*=ad-], [class*=adsbygoogle]"

        private val IMAGE_SOURCE_ATTRIBUTES = listOf(
            "data-src",
            "data-original",
            "data-original-src",
            "data-actualsrc",
            "data-lazy-src",
            "src",
        )

        private val IMAGE_ATTRIBUTE_NAME = Regex("[A-Za-z0-9_-]+")

        private val CODE_CHROME_TOKENS = listOf(
            "line-number",
            "line_number",
            "pre-numbering",
            "hljs-ln",
            "code-toolbar",
            "copy-button",
            "code-copy",
            "copy-btn",
            "lang-label",
            "code-lang",
        )

        private val LANGUAGE_CLASS_PATTERN = Regex("(?:^|\\s)(?:language|lang)-([A-Za-z0-9_+#.-]+)")
        private val BRUSH_PATTERN = Regex("brush\\s*:\\s*([A-Za-z0-9_+#.-]+)", RegexOption.IGNORE_CASE)

        private val LANGUAGE_ALIASES = mapOf(
            "js" to "javascript",
            "jsx" to "javascript",
            "ts" to "typescript",
            "tsx" to "typescript",
            "kt" to "kotlin",
            "kts" to "kotlin",
            "py" to "python",
            "sh" to "bash",
            "shell" to "bash",
            "zsh" to "bash",
            "html" to "xml",
            "htm" to "xml",
            "c++" to "cpp",
            "c#" to "csharp",
            "cs" to "csharp",
            "objc" to "objectivec",
            "objective-c" to "objectivec",
        )
    }
}
