package per.goweii.wanandroid.core.web.reader.site

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JuejinPageRecoveryTest {
    private val url = "https://juejin.cn/post/7460161169523015734"
    private val body = "这里是文章内容，包含 Android 开发示例。".repeat(16)

    @Test
    fun onlySameJuejinPostCanRecover() = runTest {
        assertTrue(JuejinPageRecovery.samePost(url, "$url/?from=feed#comments"))
        assertTrue(JuejinPageRecovery.samePost(url, url.replace("juejin.cn", "m.juejin.cn")))
        for (other in listOf(
            "${url}1", "https://juejin.cn/", "$url/edit",
            url.replace("juejin.cn", "juejin.cn.example.org"),
            url.replace("https", "file"),
        )) {
            assertNull(JuejinPageRecovery.recover(url, other) { error("不能读取其它页面") })
        }
    }

    @Test
    fun lateArticleReusesReaderPipelineAndPreservesMetadata() = runBlocking {
        val html = """
            <article>
              <h1 class="article-title">一篇文章</h1><span class="author-name">作者</span><time>2026-01-05</time>
              <div class="article-content"><p onclick="bad()">$body</p><script>bad()</script>
                <pre><code class="language-kt">val a = 42</code></pre>
                <img src="/img.png" onerror="bad()"><div class="comment">评论区</div>
              </div>
            </article>
        """.trimIndent()
        var calls = 0
        val doc = requireNotNull(JuejinPageRecovery.recover(url, "$url?from=feed") {
            if (++calls == 1) "null" else Json.encodeToString(html)
        })
        assertEquals(2, calls)
        assertEquals(url, doc.sourceUrl)
        assertEquals("juejin", doc.meta.parserId)
        assertEquals("一篇文章", doc.title)
        assertEquals("作者", doc.byline)
        assertEquals("2026-01-05", doc.publishedAt)
        assertTrue(doc.plainText.contains(body))
        assertFalse(doc.contentHtml.contains("bad()"))
        assertFalse(doc.contentHtml.contains("评论区"))
        val dom = Jsoup.parseBodyFragment(doc.contentHtml)
        assertEquals("kotlin", dom.selectFirst("pre code")?.attr("data-lang"))
        assertEquals("https://juejin.cn/img.png", dom.selectFirst("img")?.attr("src"))
    }

    @Test
    fun missingBodyLeavesOriginalPageAfterBoundedAttempts() = runTest {
        var attempts = 0
        assertNull(JuejinPageRecovery.recover(url, url) { attempts++; "null" })
        assertEquals(5, attempts)
    }

    @Test(expected = CancellationException::class)
    fun navigationCancellationStopsRecovery() {
        runBlocking { JuejinPageRecovery.recover(url, url) { throw CancellationException("navigated") } }
    }
}
