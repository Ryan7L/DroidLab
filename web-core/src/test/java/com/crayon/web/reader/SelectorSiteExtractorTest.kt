package com.crayon.web.reader

import com.crayon.web.reader.extract.SelectorSiteExtractor
import com.crayon.web.reader.extract.SiteExtractorMatch
import com.crayon.web.reader.model.FetchedPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectorSiteExtractorTest {

    private val body = "这一段用于验证动态站点规则的正文内容，长度足够并通过基础结构检查。".repeat(8)

    @Test
    fun `selector based rule matches hosts and extracts normalized metadata`() {
        val extractor = SelectorSiteExtractor(
            id = "remote:example",
            siteId = "example",
            version = 7,
            matchRules = listOf(
                SiteExtractorMatch(
                    hosts = listOf("example.com"),
                    urlRegex = """https://example\.com/posts/\d+""",
                ),
            ),
            titleSelectors = listOf("h1.post-title"),
            bylineSelectors = listOf(".author"),
            publishedAtSelectors = listOf(".meta"),
            contentSelectors = listOf("#article", ".content"),
            removeSelectors = listOf(".ad"),
            imageSourceAttributes = listOf("data-original-src"),
        )
        val html = """
            <html><body>
              <h1 class="post-title">动态规则标题</h1>
              <span class="author">作者甲</span>
              <span class="meta">已于 2026-08-21 11:42:18 修改</span>
              <div id="article">
                <p>$body</p>
                <div class="ad">广告不进入正文</div>
                <img data-original-src="/img/a.png" alt="示意图">
              </div>
            </body></html>
        """.trimIndent()

        assertTrue(extractor.matches("https://example.com/posts/123"))
        assertFalse(extractor.matches("https://example.com/projects/123"))
        assertFalse(extractor.matches("https://evil.example/posts/123"))

        val article = extractor.extract(
            FetchedPage("https://example.com/posts/123", "https://example.com/posts/123", html),
        )

        assertNotNull(article)
        assertEquals("动态规则标题", article!!.title)
        assertEquals("作者甲", article.byline)
        assertEquals("2026-08-21 11:42:18", article.publishedAt)
        assertFalse(article.contentHtml.contains("广告不进入正文"))
        assertTrue(article.contentHtml.contains("data-original-src"))
        assertEquals(listOf("data-original-src"), article.imageSourceAttributes)
    }

    @Test
    fun `alt domain and metadata fallback work`() {
        val extractor = SelectorSiteExtractor(
            id = "remote:alt",
            siteId = "alt",
            version = 1,
            matchRules = listOf(
                SiteExtractorMatch(hosts = listOf("fallback.example"), urlRegex = null),
                SiteExtractorMatch(
                    hosts = listOf("alt.example"),
                    urlRegex = """https://alt\.example/s/.*""",
                ),
            ),
            contentSelectors = listOf("#content"),
        )
        val page = FetchedPage(
            "https://alt.example/s/1",
            "https://alt.example/s/1",
            """<html><head><meta property="og:title" content="备用标题"><meta name="author" content="备用作者"></head><body><div id="content"><p>${"正文".repeat(120)}</p></div></body></html>""",
        )

        assertTrue(extractor.matches("https://alt.example/s/1"))
        assertFalse(extractor.matches("https://alt.example/other/1"))

        val article = extractor.extract(page)
        assertNotNull(article)
        assertEquals("备用标题", article!!.title)
        assertEquals("备用作者", article.byline)
    }
}
