package per.goweii.wanandroid.feature.reader

import androidx.annotation.StringRes
import com.crayon.web.reader.model.ArticleDocument
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionAnchor
import per.goweii.wanandroid.core.web.reader.discussion.ReaderDiscussion

/**
 * 阅读页正文加载状态机：互斥表达加载中、阅读正文、原网页降级与错误状态，
 * 避免降级模式下残留旧 `ArticleDocument` 污染分享/朗读逻辑。
 */
sealed interface ReaderPageState {
    data object Loading : ReaderPageState
    
    data class Content(
        val document: ArticleDocument,
        val renderedHtml: String,
        val restoreProgress: Float = 0f,
        val discussion: ReaderDiscussion? = null,
        val discussionSectionHtml: String? = null,
        val discussionRevision: Int = 0,
        val restoreAnchor: DiscussionAnchor? = null,
    ) : ReaderPageState
    
    data class BrowserFallback(
        val url: String,
        val reason: String,
        val allowArticleRecovery: Boolean = false,
    ) : ReaderPageState
    
    data class Error(
        val message: String,
        val httpStatusCode: Int? = null,
        val url: String = "",
    ) : ReaderPageState
}

/**
 * 阅读页 UI 状态快照。
 */
data class ReaderUiState(
    val pageState: ReaderPageState = ReaderPageState.Loading,
    val title: String = "",
    val collected: Boolean = false,
    val readLater: Boolean = false,
    val isCollectInFlight: Boolean = false,
) {
    /** 当前处于阅读模式时的有效文档；降级或加载中返回 `null`。 */
    val activeDocument: ArticleDocument?
        get() = (pageState as? ReaderPageState.Content)?.document
}

/**
 * 阅读页一次性 UI 事件（通过 `Channel.BUFFERED` 消费，不随状态重建重复触发）。
 */
sealed interface ReaderUiEvent {
    data class ShowMessage(val text: String) : ReaderUiEvent
    data class ShowMessageRes(@StringRes val resId: Int) : ReaderUiEvent
    data class CollectFeedback(val collected: Boolean) : ReaderUiEvent
}
