package per.goweii.wanandroid.core.web.reader.discussion

import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.util.ContentUtils

/** 问答回答区域的加载状态，用于渐进式先显题干、后刷回答及局部重试。 */
enum class DiscussionLoadState {
    LOADING,
    READY,
    FAILED,
}

/** 问答阅读位置锚点（优先按回答 ID 与相对偏移恢复，避免因回答重排或点赞变化漂移）。 */
data class DiscussionAnchor(
    val answerId: Int,
    val offsetPx: Int = 0,
)

/** 与题干分开加载的讨论。区分加载中、空列表、加载失败与部分未完整加载。 */
data class ReaderDiscussion(
    val answers: List<DiscussionPost> = emptyList(),
    val incomplete: Boolean = false,
    val loadState: DiscussionLoadState = DiscussionLoadState.READY,
) {
    /** 朗读题干和一级回答，跳过目录、统计和折叠的楼内讨论。 */
    fun speechHtml(question: ArticleDocument): String = buildString {
        append(question.contentHtml)
        answers.forEach {
            append("<h2>").append(ContentUtils.escapeHtml(it.author)).append(" 回答</h2>")
            append(it.contentHtml)
        }
    }
}

/** contentHtml 与 ArticleDocument 一样，必须先经过标准化和白名单清洗。 */
data class DiscussionPost(
    val id: Int,
    val author: String,
    val date: String,
    val likes: Int,
    val contentHtml: String,
    val preview: String,
    val replyTo: String? = null,
    val replies: List<DiscussionPost> = emptyList(),
)
