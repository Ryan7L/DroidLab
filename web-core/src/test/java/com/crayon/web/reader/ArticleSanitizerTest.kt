package com.crayon.web.reader

import com.crayon.web.reader.sanitize.ArticleSanitizer
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleSanitizerTest {

    private val sanitizer = ArticleSanitizer()

    @Test
    fun `unsafe tags attributes and protocols are removed while article content remains`() {
        val input = """
            <article class="post">
              <h2 onclick="alert(1)">标题</h2>
              <p>正文<script>alert('xss')</script>内容</p>
              <a href="javascript:alert(1)">坏链接</a>
              <img src="https://example.com/a.png" onerror="alert(1)" class="cover" style="width:1px">
              <pre><code data-lang="kotlin" class="hljs">val a = 1 &lt; 2</code></pre>
              <iframe src="https://evil.example/"></iframe>
              <form action="https://evil.example/"><input name="q"></form>
              <style>p { color: red }</style>
              <div style="background:url(https://evil.example/)">段落</div>
            </article>
        """.trimIndent()

        val html = sanitizer.sanitize(input, "https://example.com/post")
        val body = Jsoup.parseBodyFragment(html)

        assertTrue(body.select("script, iframe, form, input, style").isEmpty())
        assertTrue(body.select("[onclick], [onerror], [style], [class]").isEmpty())
        assertFalse(html.contains("alert('xss')"))
        assertEquals("标题", body.selectFirst("h2")?.text())
        assertTrue(body.selectFirst("a")?.attr("href").orEmpty().isEmpty())
        assertEquals("https://example.com/a.png", body.selectFirst("img")?.attr("src"))
        assertEquals("kotlin", body.selectFirst("pre > code")?.attr("data-lang"))
        assertEquals("val a = 1 < 2", body.selectFirst("pre > code")?.text())
    }

    @Test
    fun `relative image source is resolved against base uri`() {
        val html = sanitizer.sanitize(
            """<p>图</p><img src="../img/1.png" alt="图">""",
            "https://example.com/posts/1/",
        )
        assertEquals(
            "https://example.com/posts/img/1.png",
            Jsoup.parseBodyFragment(html).selectFirst("img")?.attr("src"),
        )
    }
}
