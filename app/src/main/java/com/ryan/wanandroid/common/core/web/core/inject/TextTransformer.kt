package com.ryan.wanandroid.common.core.web.core.inject

import com.ryan.wanandroid.common.core.web.core.model.WebRequestContext
import java.util.regex.Pattern

/**
 * 纯文本 Transformer：把一个文本变成另一个文本。
 * 尽量保持"纯函数"特性：只改写输入字符串，不做网络/IO。
 */
fun interface TextTransformer {
    fun transform(input: String, requestContext: WebRequestContext): String
}

/** HTML 注入/改写 Transformer 的语义别名。 */
typealias HtmlTransformer = TextTransformer

/**
 * HTML 注入工具：提供"把脚本/CSS 注入 head/body"的通用能力。
 *
 * 不使用复杂 HTML 解析器，原因是 shouldInterceptRequest 链路要尽量轻量。
 * 注入策略是"尽可能注入、否则原样返回"，永不抛异常。
 */
object HtmlInjectUtils {
    private val headClosePattern = Pattern.compile("</head\\s*>", Pattern.CASE_INSENSITIVE)
    private val bodyClosePattern = Pattern.compile("</body\\s*>", Pattern.CASE_INSENSITIVE)

    /**
     * 将脚本注入到 </head> 之前；如果没有 head，则尝试 </body>；都没有则原样返回。
     */
    fun injectScriptIntoHeadOrBody(html: String, rawScriptJs: String): String {
        val snippet = buildString {
            append("\n<script>\n")
            append(rawScriptJs)
            append("\n</script>\n")
        }
        return injectBeforeClosingTag(html, headClosePattern, snippet)
            ?: injectBeforeClosingTag(html, bodyClosePattern, snippet)
            ?: html
    }

    /**
     * 将 CSS 注入到 </head> 之前；如果没有 head，则原样返回。
     */
    fun injectStyleIntoHead(html: String, rawCss: String): String {
        val snippet = buildString {
            append("\n<style>\n")
            append(rawCss)
            append("\n</style>\n")
        }
        return injectBeforeClosingTag(html, headClosePattern, snippet) ?: html
    }

    private fun injectBeforeClosingTag(
        html: String, closeTagPattern: Pattern, snippet: String
    ): String? {
        return try {
            val matcher = closeTagPattern.matcher(html)
            if (!matcher.find()) return null
            val start = matcher.start()
            buildString(html.length + snippet.length) {
                append(html, 0, start)
                append(snippet)
                append(html, start, html.length)
            }
        } catch (_: Exception) {
            null
        }
    }
}
