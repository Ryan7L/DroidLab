package com.crayon.web.reader

import com.crayon.web.reader.extract.ReadabilityExtractor
import com.crayon.web.reader.model.FetchedPage
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadabilityExtractorTest {

    @Test
    fun `article element is selected and noise is excluded`() {
        val bodyText = "这是一段用于测试通用正文提取的较长技术文章正文，".repeat(12)
        val html = """
            <html>
              <head>
                <title>站点标题</title>
                <meta property="og:title" content="真正的文章标题">
                <meta name="author" content="作者甲">
              </head>
              <body>
                <nav>首页 推荐 关于我们</nav>
                <article>
                  <h1>真正的文章标题</h1>
                  <p>$bodyText</p>
                  <p>$bodyText</p>
                  <pre><code class="language-kotlin">val x = 1</code></pre>
                </article>
                <div class="comments">评论内容不应进入正文</div>
              </body>
            </html>
        """.trimIndent()

        val article = ReadabilityExtractor().extract(
            FetchedPage("https://example.com/a", "https://example.com/a", html),
        )

        assertNotNull(article)
        assertTrue(article!!.contentHtml.contains("这是一段用于测试通用正文提取"))
        assertTrue(!article.contentHtml.contains("评论内容不应进入正文"))
        assertTrue(!article.contentHtml.contains("首页 推荐 关于我们"))
        assertTrue(article.title.contains("真正的文章标题"))
    }
}
