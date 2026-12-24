package per.goweii.wanandroid.core.web.reader

import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.reader.model.ArticleHeading
import com.crayon.web.reader.model.ExtractionMeta
import com.crayon.web.reader.render.ReaderHtmlRenderer
import com.crayon.web.theme.ReaderTypography
import com.crayon.web.theme.WebTheme
import com.crayon.web.theme.WebThemeColors
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionLoadState
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionPost
import per.goweii.wanandroid.core.web.reader.discussion.ReaderDiscussion

class WanReaderHtmlRendererTest {
    private val baseUrl = "https://appassets.androidplatform.net/assets/reader"
    private val renderer = WanReaderHtmlRenderer(baseUrl)

    private val document = ArticleDocument(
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
    private val theme = WebTheme(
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

    private val typography = ReaderTypography.from(17, 1f)

    @Test
    fun `ordinary articles delegate unchanged to the shared renderer`() {
        val original = ReaderHtmlRenderer(baseUrl).render(document, theme, typography)
        assertEquals(original, renderer.render(document, theme, typography))
    }

    @Test
    fun `discussion has a navigable index and collapsed replies without injecting metadata`() {
        val reply = DiscussionPost(9, "读者", "今天", 0, "<p>楼内讨论</p>", "讨论", "<img>")
        val answer = DiscussionPost(7, "<b>作者</b>", "昨天", 8, "<pre><code>abc</code></pre>",
            "<img src=x>", replies = listOf(reply))
        val discussion = ReaderDiscussion(listOf(answer, answer.copy(id = 4, replies = emptyList())))
        val dom = Jsoup.parse(renderer.render(document, theme, typography, discussion))
        assertEquals(ReaderHtmlRenderer.CSP, dom.selectFirst("meta[http-equiv]")?.attr("content"))
        assertEquals(listOf("$baseUrl/runtime.css", "$baseUrl/wan-discussion.css"),
            dom.select("link[rel=stylesheet]").eachAttr("href"))
        assertEquals(listOf("$baseUrl/highlight.min.js", "$baseUrl/runtime.js", "$baseUrl/wan-discussion.js"),
            dom.select("script").eachAttr("src"))
        assertFalse(dom.body().text().contains("分钟阅读"))
        assertEquals(2, dom.select(".qa-answer").size)
        assertEquals(1, dom.select("#answer-7 details:not([open]) .qa-reply").size)
        assertEquals(2, dom.select(".qa-answer .reader-content pre code").size)
        assertEquals(0, dom.select("body img, body script, .qa-author b").size)
        assertEquals(listOf("reader-question", "answer-7", "answer-4"),
            dom.select("#qa-index [data-target]").eachAttr("data-target"))
        assertTrue(discussion.speechHtml(document).contains("abc"))
        assertFalse(discussion.speechHtml(document).contains("楼内讨论"))
    }

    @Test
    fun `empty and unavailable answers keep the question with different notices`() {
        val empty = renderer.render(document, theme, typography, ReaderDiscussion())
        val failed = renderer.render(document, theme, typography, ReaderDiscussion(incomplete = true))
        assertTrue(empty.contains("还没有回答"))
        assertFalse(empty.contains("qa-open"))
        assertTrue(failed.contains("回答暂时无法加载"))
        assertTrue(failed.contains("安全正文"))
        assertTrue(failed.contains("查看原网页"))
    }

    @Test
    fun `collapsed reply images defer src to data-reply-src at render time`() {
        val reply = DiscussionPost(
            id = 11,
            author = "读者",
            date = "今天",
            likes = 0,
            contentHtml = """<p><img src="https://example.com/reply.png" alt="配图"></p>""",
            preview = "图片",
        )
        val answer = DiscussionPost(
            id = 10,
            author = "答主",
            date = "今天",
            likes = 1,
            contentHtml = """<p><img src="https://example.com/answer.png"></p>""",
            preview = "图片",
            replies = listOf(reply),
        )
        val dom = Jsoup.parse(renderer.render(document, theme, typography, ReaderDiscussion(listOf(answer))))
        val answerImg = dom.selectFirst(".qa-answer > .reader-content img")!!
        assertEquals("https://example.com/answer.png", answerImg.attr("src"))
        assertFalse(answerImg.hasAttr("data-reply-src"))

        val replyImg = dom.selectFirst(".qa-reply img")!!
        assertFalse(replyImg.hasAttr("src"))
        assertEquals("https://example.com/reply.png", replyImg.attr("data-reply-src"))
    }

    @Test
    fun `loading and failed discussion states render progressive container and local retry`() {
        val loadingHtml = renderer.render(
            document,
            theme,
            typography,
            ReaderDiscussion(incomplete = true, loadState = DiscussionLoadState.LOADING),
        )
        val loadingDom = Jsoup.parse(loadingHtml)
        assertEquals("正在加载回答…", loadingDom.selectFirst("#qa-discussion-root .qa-loading")?.text())
        assertTrue(loadingDom.select("#qa-retry").isEmpty())

        val failedSection = renderer.renderDiscussionSection(
            document,
            ReaderDiscussion(incomplete = true, loadState = DiscussionLoadState.FAILED),
        )
        val failedDom = Jsoup.parseBodyFragment(failedSection)
        assertEquals("重新加载回答", failedDom.selectFirst("#qa-retry")?.text())
        assertTrue(failedSection.contains("查看原网页"))
    }
}
