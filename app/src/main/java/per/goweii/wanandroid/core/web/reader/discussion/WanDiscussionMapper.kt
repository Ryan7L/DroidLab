package per.goweii.wanandroid.core.web.reader.discussion

import com.crayon.web.reader.normalize.ArticleNormalizer
import com.crayon.web.reader.sanitize.ArticleSanitizer
import com.crayon.web.util.ContentUtils
import org.jsoup.Jsoup
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.dto.wan.WendaCommentDto

/** 接口只提供一级回答和楼内讨论。保留服务端顺序，将更深的回复扁平展示在所属回答下。 */
internal object WanDiscussionMapper {
    private val normalizer = ArticleNormalizer()
    private val sanitizer = ArticleSanitizer()

    fun map(page: PageDto<WendaCommentDto>, questionId: Int, baseUrl: String): ReaderDiscussion {
        val seen = mutableSetOf<Int>()
        var remaining = ArticleSanitizer.MAX_INPUT_CHARS
        var incomplete = !page.over && page.pageCount > page.curPage

        fun post(item: WendaCommentDto, replyTo: String? = null): DiscussionPost? {
            if (item.articleId != 0 && item.articleId != questionId) return null
            if (item.id <= 0 || !seen.add(item.id)) return null
            val raw = item.content.ifBlank { ContentUtils.escapeHtml(item.contentMd).replace("\n", "<br>") }
            if (raw.isBlank() || raw.length > remaining) return null
            remaining -= raw.length
            val normalized = normalizer.normalize(raw, baseUrl, title = "")
            val html = sanitizer.sanitize(normalized, baseUrl)
            if (html.isBlank()) return null
            val body = Jsoup.parseBodyFragment(html).body()
            val text = ContentUtils.collapseWhitespace(body.text())
            if (text.isEmpty() && body.selectFirst("img") == null) return null
            return DiscussionPost(
                id = item.id,
                author = item.displayName(),
                date = item.niceDate,
                likes = item.zan.coerceAtLeast(0),
                contentHtml = html,
                preview = text.take(64).ifEmpty { "图片" },
                replyTo = replyTo,
            )
        }

        val answers = page.datas.mapNotNull { root ->
            val answer = post(root) ?: run {
                incomplete = true
                return@mapNotNull null
            }
            val replies = mutableListOf<DiscussionPost>()
            val pending = ArrayDeque(root.replyComments)
            // 回复可能按时间倒序返回。先建立匿名映射，避免引用时展示被回复者的原名。
            val authors = mutableMapOf(root.id to answer.author)
            val thread = mutableListOf<WendaCommentDto>()
            while (pending.isNotEmpty()) {
                val reply = pending.removeFirst()
                authors[reply.id] = reply.displayName()
                thread.add(reply)
                pending.addAll(reply.replyComments)
            }
            for (reply in thread) {
                val target = authors[reply.replyCommentId] ?: reply.toUserName.takeIf { it.isNotBlank() }
                val mapped = post(reply, target)
                if (mapped == null) {
                    incomplete = true
                    continue
                }
                replies.add(mapped)
            }
            answer.copy(replies = replies)
        }
        return ReaderDiscussion(answers, incomplete)
    }

    private fun WendaCommentDto.displayName() =
        if (anonymous == 1) "匿名用户" else userName.trim().ifEmpty { "匿名用户" }
}
