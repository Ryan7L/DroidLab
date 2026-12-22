package com.crayon.web.reader

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.reader.model.ReaderFailureReason
import com.crayon.web.reader.model.ReaderResult
import com.crayon.web.util.ContentUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderPipelineTest {

    private val bodyText = "这是一段足够长的技术文章正文，用来验证提取、标准化和清洗链路能够正常工作。".repeat(6)

    @Test
    fun `site extractor result is normalized sanitized and documented`() {
        val extractor = object : SiteExtractor {
            override val id = "fake-site"
            override val version = 3
            override val siteId = "fake"
            override fun matches(url: String) = url.contains("example.com")
            override fun extract(page: FetchedPage) = ExtractedArticle(
                title = "标题",
                contentHtml = """<p>$bodyText<script>alert(1)</script></p>""",
                byline = "作者",
                publishedAt = "2026-12-15",
            )
        }
        val result = ReaderPipeline().extract(
            page = FetchedPage("https://example.com/a", "https://example.com/a", "<html></html>"),
            siteExtractors = listOf(extractor),
            ruleSetVersion = "rules-v1",
        )

        assertTrue(result is ReaderResult.Success)
        val document = (result as ReaderResult.Success).document
        assertEquals("fake", document.siteId)
        assertEquals("fake-site", document.meta.parserId)
        assertEquals(3, document.meta.parserVersion)
        assertEquals("rules-v1", document.meta.ruleSetVersion)
        assertEquals("作者", document.byline)
        assertEquals("https://example.com/a", document.finalUrl)
        assertFalse(document.contentHtml.contains("<script"))
        assertEquals(64, document.id.length)
        assertEquals(document.meta.contentHash, ContentUtils.sha256Hex(document.contentHtml))
    }

    @Test
    fun `generic extractor is used when site extractor returns nothing`() {
        val site = object : SiteExtractor {
            override val id = "empty-site"
            override val version = 1
            override val siteId = "empty"
            override fun matches(url: String) = true
            override fun extract(page: FetchedPage): ExtractedArticle? = null
        }
        val html = """
            <html><head><title>备用正文</title></head><body>
              <article><h1>备用正文</h1><p>$bodyText</p><p>$bodyText</p></article>
            </body></html>
        """.trimIndent()

        val result = ReaderPipeline().extract(
            page = FetchedPage("https://other.example/a", "https://other.example/a", html),
            siteExtractors = listOf(site),
        )

        assertTrue(result is ReaderResult.Success)
        val document = (result as ReaderResult.Success).document
        assertEquals("readability", document.meta.parserId)
        assertEquals(null, document.siteId)
    }

    @Test
    fun `short access wall fails with quality reason`() {
        val site = object : SiteExtractor {
            override val id = "wall"
            override val version = 1
            override val siteId = "wall"
            override fun matches(url: String) = true
            override fun extract(page: FetchedPage) = ExtractedArticle(
                title = "请登录",
                contentHtml = "<p>请登录后查看全文</p>",
            )
        }
        val result = ReaderPipeline().extract(
            page = FetchedPage("https://wall.example/a", "https://wall.example/a", "<html></html>"),
            siteExtractors = listOf(site),
        )

        assertTrue(result is ReaderResult.Failure)
        assertEquals(ReaderFailureReason.LOW_QUALITY, (result as ReaderResult.Failure).reason)
    }

    @Test
    fun `style text does not inflate quality and date metadata is extracted`() {
        val site = object : SiteExtractor {
            override val id = "styled"
            override val version = 1
            override val siteId = "styled"
            override fun matches(url: String) = true
            override fun extract(page: FetchedPage) = ExtractedArticle(
                title = "标题",
                publishedAt = "已于 2026-08-21 11:42:18 修改",
                contentHtml = """
                    <style>${"body { color: red; }\n".repeat(200)}</style>
                    <img data-original-src="/img/a.png" alt="图">
                    <p>太短的正文</p>
                """.trimIndent(),
            )
        }

        val result = ReaderPipeline().extract(
            page = FetchedPage("https://styled.example/a", "https://styled.example/a", "<html></html>"),
            siteExtractors = listOf(site),
        )

        assertTrue(result is ReaderResult.Failure)
        assertEquals(ReaderFailureReason.LOW_QUALITY, (result as ReaderResult.Failure).reason)
    }

    @Test
    fun `remote image attributes from extracted article are applied before sanitization`() {
        val site = object : SiteExtractor {
            override val id = "lazy"
            override val version = 1
            override val siteId = "lazy"
            override fun matches(url: String) = true
            override fun extract(page: FetchedPage) = ExtractedArticle(
                title = "标题",
                publishedAt = "已于 2026-08-21 11:42:18 修改",
                contentHtml = """<p>$bodyText</p><img data-hot-src="/img/a.png" alt="图">""",
                imageSourceAttributes = listOf("data-hot-src"),
            )
        }

        val result = ReaderPipeline().extract(
            page = FetchedPage("https://lazy.example/a", "https://lazy.example/a", "<html></html>"),
            siteExtractors = listOf(site),
        )

        assertTrue(result is ReaderResult.Success)
        val document = (result as ReaderResult.Success).document
        assertTrue(document.contentHtml.contains("https://lazy.example/img/a.png"))
        assertEquals("2026-08-21 11:42:18", document.publishedAt)
    }
}
