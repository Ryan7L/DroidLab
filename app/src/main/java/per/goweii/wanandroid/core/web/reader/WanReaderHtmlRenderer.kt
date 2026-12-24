package per.goweii.wanandroid.core.web.reader

import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.reader.render.ReaderHtmlRenderer
import com.crayon.web.theme.ReaderTypography
import com.crayon.web.theme.WebTheme
import com.crayon.web.theme.WebThemeCss
import com.crayon.web.util.ContentUtils.escapeHtml
import org.jsoup.Jsoup
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionLoadState
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionPost
import per.goweii.wanandroid.core.web.reader.discussion.ReaderDiscussion

/** 普通文章委托给 web-core；问答使用 App 自有模板，复用本地阅读资源、主题和 CSP。 */
class WanReaderHtmlRenderer(assetBaseUrl: String) {
    private val articles = ReaderHtmlRenderer(assetBaseUrl)
    private val baseUrl = escapeHtml(assetBaseUrl.trimEnd('/') + "/")

    fun render(
        document: ArticleDocument,
        theme: WebTheme,
        typography: ReaderTypography,
        discussion: ReaderDiscussion? = null,
    ): String {
        if (discussion == null) return articles.render(document, theme, typography)
        return """
            <!DOCTYPE html>
            <html lang="zh-CN">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
              <meta http-equiv="Content-Security-Policy" content="${ReaderHtmlRenderer.CSP}">
              <meta name="referrer" content="no-referrer">
              <meta name="format-detection" content="telephone=no">
              <title>${escapeHtml(document.title)}</title>
              <style>${WebThemeCss.readerDocumentCss(theme, typography)}</style>
              <link rel="stylesheet" href="${baseUrl}runtime.css">
              <link rel="stylesheet" href="${baseUrl}wan-discussion.css">
              <script src="${baseUrl}highlight.min.js" defer></script>
              <script src="${baseUrl}runtime.js" defer></script>
              <script src="${baseUrl}wan-discussion.js" defer></script>
            </head>
            <body>
              <main class="reader-shell">${discussionBody(document, discussion)}</main>
            </body>
            </html>
        """.trimIndent()
    }

    private fun discussionBody(question: ArticleDocument, discussion: ReaderDiscussion) = buildString {
        val metaHtml = listOfNotNull(question.byline, question.publishedAt)
            .joinToString("") { "<span>${escapeHtml(it)}</span>" }
        val daily = question.title.startsWith("每日一问")
        val title = if (daily) {
            question.title.removePrefix("每日一问").trimStart(' ', '|', '｜', '：', ':').ifBlank { question.title }
        } else {
            question.title
        }
        append("""
            <article class="reader-question" id="reader-question" tabindex="-1">
              <header class="reader-header">
                <div class="qa-label">${if (daily) "每日一问" else "问答"}</div>
                <h1 class="reader-title">${escapeHtml(title)}</h1>
                <p class="reader-meta">$metaHtml</p>
              </header>
              <div class="reader-content">${question.contentHtml}</div>
            </article>
            <div id="qa-discussion-root">${renderDiscussionSection(question, discussion)}</div>
        """.trimIndent())
    }

    /** 仅渲染回答与目录区域 HTML 片段，供渐进式加载完成或局部重试后原地更新 DOM，不重刷题干。 */
    fun renderDiscussionSection(question: ArticleDocument, discussion: ReaderDiscussion): String = buildString {
        if (discussion.loadState == DiscussionLoadState.LOADING) {
            append("""<p class="qa-status qa-loading" role="status">正在加载回答…</p>""")
            return@buildString
        }
        val answers = discussion.answers
        if (answers.isNotEmpty()) {
            append("""
                <section class="qa-answers" aria-label="回答">
                  <div class="qa-bar">
                    <div class="qa-bar-title">
                      <h2>${answers.size} 个回答</h2>
                      <span id="qa-position" class="qa-position" hidden></span>
                    </div>
                    <button type="button" id="qa-open" aria-haspopup="dialog" aria-controls="qa-index">回答目录</button>
                  </div>
            """.trimIndent())
            answers.forEachIndexed { index, answer ->
                append("""<article class="qa-answer" id="answer-${answer.id}" data-answer-id="${answer.id}" data-answer-index="${index + 1}" tabindex="-1">""")
                append("""<header class="qa-author"><span class="qa-number">${number(index)}</span>""")
                appendAuthor(answer)
                append("</header>")
                append("""<div class="reader-content">${answer.contentHtml}</div>""")
                if (answer.replies.isNotEmpty()) {
                    append("""<details class="qa-thread"><summary>${answer.replies.size} 条讨论</summary>""")
                    for (reply in answer.replies) {
                        append("""<div class="qa-reply"><div class="qa-author">""")
                        appendAuthor(reply)
                        append("""</div><div class="reader-content">${deferReplyImages(reply.contentHtml)}</div></div>""")
                    }
                    append("</details>")
                }
                append("</article>")
            }
            append("</section>")
            appendIndex(answers)
        }
        if (discussion.incomplete || answers.isEmpty()) {
            val note = when {
                !discussion.incomplete -> "还没有回答"
                answers.isEmpty() -> "回答暂时无法加载"
                else -> "部分讨论未能加载"
            }
            val showRetry = discussion.loadState == DiscussionLoadState.FAILED ||
                (discussion.incomplete && answers.isEmpty())
            append("""<div class="qa-status"><p>$note</p><div class="qa-status-actions">""")
            if (showRetry) {
                append("""<button type="button" id="qa-retry" class="qa-retry">重新加载回答</button>""")
            }
            append("""<a href="${escapeHtml(question.finalUrl)}">查看原网页</a></div></div>""")
        }
    }

    private fun StringBuilder.appendAuthor(post: DiscussionPost) {
        append("<div><strong>").append(escapeHtml(post.author)).append("</strong>")
        post.replyTo?.let { append(" 回复 ").append(escapeHtml(it)) }
        if (post.date.isNotBlank()) append("<small>").append(escapeHtml(post.date)).append("</small>")
        append("</div>")
        if (post.likes > 0) append("""<span class="qa-likes">${post.likes} 赞</span>""")
    }

    private fun StringBuilder.appendIndex(answers: List<DiscussionPost>) {
        append("""
            <dialog id="qa-index" aria-label="回答目录">
              <header><strong>回答目录</strong><button type="button" id="qa-close">关闭</button></header>
              <nav aria-label="跳转到回答">
                <button type="button" data-target="reader-question">↑ 回到问题</button>
                <button type="button" id="qa-return" class="qa-return" hidden>↩ 回到刚才的回答</button>
        """.trimIndent())
        answers.forEachIndexed { index, answer ->
            append("""
                <button type="button" data-target="answer-${answer.id}">
                  <span class="qa-number">${number(index)}</span>
                  <span class="qa-entry">${escapeHtml(answer.author)}<small>${escapeHtml(answer.preview)}</small></span>
                  <span class="qa-likes">${answer.likes} 赞</span>
                </button>
            """.trimIndent())
        }
        append("</nav></dialog>")
    }

    /** 折叠楼内回复图片在渲染期改写为 `data-reply-src`，避免 HTML 解析阶段提前发起网络请求。 */
    private fun deferReplyImages(html: String): String {
        if (!html.contains("<img", ignoreCase = true)) return html
        val body = Jsoup.parseBodyFragment(html).body()
        body.select("img[src]").forEach { img ->
            val src = img.attr("src").trim()
            if (src.isNotEmpty()) {
                img.attr("data-reply-src", src)
                img.removeAttr("src")
            }
        }
        return body.html()
    }

    private fun number(index: Int) = (index + 1).toString().padStart(2, '0')
}
