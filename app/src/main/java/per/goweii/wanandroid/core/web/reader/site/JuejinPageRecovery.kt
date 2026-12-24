package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.ReaderPipeline
import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.reader.model.ReaderResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import java.net.URI

/** 首次抓取失败时，仅从已打开的同一篇掘金文章中读取可见正文，不再发起网络请求。 */
internal object JuejinPageRecovery {
    private val postPath = Regex("/post/([0-9]+)/?")
    private val hosts = setOf("juejin.cn", "www.juejin.cn", "m.juejin.cn")
    private const val MAX_CHARS = 1_000_000

    private fun postId(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (uri.host?.lowercase() !in hosts) return null
        if (!uri.scheme.equals("https", true) && !uri.scheme.equals("http", true)) return null
        return postPath.matchEntire(uri.rawPath.orEmpty())?.groupValues?.get(1)
    }

    fun samePost(requested: String, current: String): Boolean {
        val id = postId(requested) ?: return false
        return id == postId(current)
    }

    /** JS 仅返回题名、作者、时间和文章区。异步加载时作有限次等待，失败则保留原网页。 */
    suspend fun recover(
        requestedUrl: String,
        currentUrl: String,
        evaluate: suspend (String) -> String?,
    ): ArticleDocument? {
        val id = postId(requestedUrl) ?: return null
        if (id != postId(currentUrl)) return null
        val script = snapshotScript(id)
        return withTimeoutOrNull(6_000L) {
            var previous: String? = null
            for (waitMs in listOf(0L, 300L, 700L, 1_200L, 2_000L)) {
                delay(waitMs)
                val raw = evaluate(script) ?: continue
                if (raw == "null" || raw == previous || raw.length > MAX_CHARS * 6 + 2) continue
                previous = raw
                val article = withContext(Dispatchers.Default) {
                    val html = runCatching { Json.decodeFromString<String>(raw) }.getOrNull()
                        ?.takeIf { it.isNotBlank() && it.length <= MAX_CHARS } ?: return@withContext null
                    // 仅使用掘金提取器，避免通用兜底把推荐、登录提示等误当作正文。
                    val result = ReaderPipeline(fallbackExtractor = JuejinSiteExtractor()).extract(
                        page = FetchedPage(requestedUrl, currentUrl, html),
                        siteExtractors = emptyList(),
                    )
                    (result as? ReaderResult.Success)?.document
                }
                if (article != null) return@withTimeoutOrNull article
            }
            null
        }
    }

    private fun snapshotScript(id: String) = """
        (function () {
          if (location.pathname.replace(/\/$/, '') !== '/post/$id') return null;
          var body = document.querySelector('#article-root .markdown-body, #article-root .article-viewer')
              || document.querySelector('#article-root, article .article-content, article .markdown-body');
          var title = document.querySelector('h1.article-title, article h1');
          if (!title || !body || !body.getClientRects().length || !body.innerText.trim()) return null;
          var article = document.createElement('article');
          function addText(selector, tag, className) {
            var source = document.querySelector(selector);
            if (!source) return;
            var node = document.createElement(tag);
            node.className = className;
            node.textContent = source.innerText.trim();
            article.appendChild(node);
          }
          addText('h1.article-title, article h1', 'h1', 'article-title');
          addText('.author-info-block .username, .author-name, .article-author', 'span', 'author-name');
          addText('.author-info-block time, article time, .publish-time', 'time', 'time');
          var content = body.cloneNode(true);
          content.className = 'article-content';
          content.querySelectorAll('style,script,iframe,form,button,nav,aside,[hidden],[aria-hidden="true"]')
              .forEach(function (node) { node.remove(); });
          article.appendChild(content);
          var html = article.outerHTML;
          return html.length <= $MAX_CHARS ? html : null;
        })()
    """.trimIndent()
}
