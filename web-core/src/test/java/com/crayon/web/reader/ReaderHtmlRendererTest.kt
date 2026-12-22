package com.crayon.web.reader

import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.reader.model.ArticleHeading
import com.crayon.web.reader.model.ExtractionMeta
import com.crayon.web.reader.render.ReaderHtmlRenderer
import com.crayon.web.theme.ReaderTypography
import com.crayon.web.theme.WebTheme
import com.crayon.web.theme.WebThemeColors
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderHtmlRendererTest {
    private val renderer = ReaderHtmlRenderer("https://appassets.androidplatform.net/assets/reader")

    @Test
    fun `rendered document escapes metadata and only references local runtime`() {
        val document = ArticleDocument(
            id = "id",
            sourceUrl = "https://example.com/a",
            finalUrl = "https://example.com/a",
            siteId = null,
            title = """标题 <script>alert(1)</script>""",
            byline = "作者 & 同事",
            publishedAt = "2026-12-15",
            contentHtml = "<p>安全正文</p>",
            plainText = "安全正文",
            headings = listOf(ArticleHeading(1, "标题")),
            meta = ExtractionMeta(
                parserId = "readability",
                parserVersion = 1,
                normalizerVersion = 1,
                sanitizerVersion = 1,
                extractedAt = 0L,
                contentHash = "hash",
            ),
        )
        val theme = WebTheme(
            isDark = false,
            colors = WebThemeColors(
                0xFFF8F9FC.toInt(),
                0xFF161C2A.toInt(),
                0xFFF3F5FA.toInt(),
                0xFFEBEFF9.toInt(),
                0xFF4D5870.toInt(),
                0xFF2359B1.toInt(),
                0xFFFFFFFF.toInt(),
                0xFFDCE7FF.toInt(),
                0xFF19335E.toInt(),
                0xFFD5DCEB.toInt(),
            ),
        )

        val html = renderer.render(document, theme, ReaderTypography.from(17, 1f))

        assertTrue(html.contains("https://appassets.androidplatform.net/assets/reader/runtime.js"))
        assertTrue(html.contains("https://appassets.androidplatform.net/assets/reader/highlight.min.js"))
        assertTrue(html.contains("Content-Security-Policy"))
        assertTrue(html.contains("标题 &lt;script&gt;alert(1)&lt;/script&gt;"))
        assertFalse(html.contains("作者 & 同事"))
        assertTrue(html.contains("作者 &amp; 同事"))
    }
}
