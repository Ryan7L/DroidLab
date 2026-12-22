package com.crayon.web.reader

import com.crayon.web.reader.normalize.ArticleNormalizer
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleNormalizerTest {

    private val normalizer = ArticleNormalizer()

    @Test
    fun `lazy image code language line numbers and relative links are normalized`() {
        val input = """
            <article>
              <h1>文章标题</h1>
              <p>正文 <a href="/docs/guide">指南</a></p>
              <pre class="language-kotlin"><code class="language-kotlin"><span class="hljs-comment">// 注释保留</span>
            val answer = 42
              </code><ul class="pre-numbering"><li>1</li><li>2</li></ul></pre>
              <img data-src="/img/cover.png" src="data:image/gif;base64,R0lGOD" alt="封面">
              <img data-original-src="//cdn.example.com/lazy.jpg" alt="懒加载">
            </article>
        """.trimIndent()

        val html = normalizer.normalize(input, "https://example.com/posts/1", "文章标题")
        val body = Jsoup.parseBodyFragment(html)

        assertTrue(body.select("h1").isEmpty())
        assertEquals("https://example.com/docs/guide", body.selectFirst("a")?.attr("href"))
        assertEquals("https://example.com/img/cover.png", body.selectFirst("img")?.attr("src"))
        assertEquals("封面", body.selectFirst("img")?.attr("alt"))
        assertEquals(
            "https://cdn.example.com/lazy.jpg",
            body.select("img").firstOrNull { it.attr("alt") == "懒加载" }?.attr("src"),
        )

        val code = body.selectFirst("pre > code")
        assertEquals("kotlin", code?.attr("data-lang"))
        assertTrue(code!!.wholeText().contains("// 注释保留"))
        assertTrue(code.wholeText().contains("val answer = 42"))
        assertTrue(code.wholeText().contains("  ")) // 缩进保留
        assertFalse(html.contains("pre-numbering"))
        assertFalse(html.contains("data:image/gif"))
    }

    @Test
    fun `code block without nested code element still becomes reader compatible`() {
        val html = normalizer.normalize(
            """<pre data-lang="java">class A {
    int x = 1;
}</pre>""",
            "https://example.com/a",
            "A",
        )
        val code = Jsoup.parseBodyFragment(html).selectFirst("pre > code")
        assertEquals("java", code?.attr("data-lang"))
        assertTrue(code!!.wholeText().contains("class A {"))
        assertTrue(code.wholeText().contains("    int x = 1;"))
    }

    @Test
    fun `leading h2 duplicate title is removed but same later section heading is kept`() {
        val html = normalizer.normalize(
            """<article><h2>文章标题</h2><p>正文第一段</p><h2>文章标题</h2></article>""",
            "https://example.com/a",
            "文章标题",
        )
        val body = Jsoup.parseBodyFragment(html)

        assertEquals(1, body.select("h2").size)
        assertTrue(body.selectFirst("h2")!!.previousElementSibling() != null)
    }
}
