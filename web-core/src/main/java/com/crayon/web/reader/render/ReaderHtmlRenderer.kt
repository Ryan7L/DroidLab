package com.crayon.web.reader.render

import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.theme.ReaderTypography
import com.crayon.web.theme.WebTheme
import com.crayon.web.theme.WebThemeCss
import com.crayon.web.util.ContentUtils
import kotlin.math.ceil

/**
 * 将主题无关的 [ArticleDocument] 渲染为可在本地安全来源加载的完整 Reader HTML。
 *
 * 原网页脚本与样式不会进入模板；页面仅引用随 App 打包在 [assetBaseUrl] 下的本地运行时资源。
 */
class ReaderHtmlRenderer(
    assetBaseUrl: String,
    private val languageTag: String = "zh-CN",
) {
    private val baseUrl: String = assetBaseUrl.let { if (it.endsWith('/')) it else "$it/" }

    /** 结合当前 [theme] 与 [typography] 生成完整 HTML 文档，供 `loadDataWithBaseURL` 加载。 */
    fun render(
        document: ArticleDocument,
        theme: WebTheme,
        typography: ReaderTypography,
    ): String {
        val metaHtml = buildList {
            document.byline?.let { add(ContentUtils.escapeHtml(it)) }
            document.publishedAt?.let { add(ContentUtils.escapeHtml(it)) }
            add("约 ${estimateReadingMinutes(document.plainText)} 分钟阅读")
        }.joinToString("") { "<span>$it</span>" }

        return """
            <!DOCTYPE html>
            <html lang="${ContentUtils.escapeHtml(languageTag)}">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
              <meta http-equiv="Content-Security-Policy" content="$CSP">
              <meta name="referrer" content="no-referrer">
              <meta name="format-detection" content="telephone=no">
              <title>${ContentUtils.escapeHtml(document.title)}</title>
              <style>${WebThemeCss.readerDocumentCss(theme, typography)}</style>
              <link rel="stylesheet" href="${baseUrl}runtime.css">
              <script src="${baseUrl}highlight.min.js" defer></script>
              <script src="${baseUrl}runtime.js" defer></script>
            </head>
            <body>
              <main class="reader-shell">
                <article class="reader-article">
                  <header class="reader-header">
                    <h1 class="reader-title">${ContentUtils.escapeHtml(document.title)}</h1>
                    <p class="reader-meta">$metaHtml</p>
                  </header>
                  <div class="reader-content">${document.contentHtml}</div>
                </article>
              </main>
            </body>
            </html>
        """.trimIndent()
    }

    /** 按中文技术文章约 420 字/分钟估算阅读时长，最少显示 1 分钟。 */
    private fun estimateReadingMinutes(plainText: String): Int =
        ceil(plainText.length / CHARS_PER_MINUTE).toInt().coerceAtLeast(1)

    companion object {
        private const val CHARS_PER_MINUTE = 420.0

        /** 模板内联 CSP：仅放行同源脚本/字体/样式与远程图片，阻断一切外部网络/子框架/媒体加载。 */
        const val CSP =
            "default-src 'none'; img-src https: http:; style-src 'self' 'unsafe-inline'; " +
                "script-src 'self'; font-src 'self'; connect-src 'none'; media-src 'none'; " +
                "frame-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'"
    }
}
