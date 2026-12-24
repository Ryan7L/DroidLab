package per.goweii.wanandroid.feature.book.viewmodel

import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.ui.state.PageViewState

/**
 * 单个教程章节条目（合并服务端文章数据与 Room 本地阅读记录）。
 */
data class BookChapterItem(
    val article: ArticleModel,
    val lastReadTime: Long = 0L,
    val readPercent: Float = 0f,
)

/**
 * 教程详情页章节列表 UI 状态快照。
 */
data class BookDetailsUiState(
    val items: List<BookChapterItem> = emptyList(),
    val isInitialLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val initialError: String? = null,
    val hasMore: Boolean = true,
) {
    val viewState: PageViewState
        get() = when {
            items.isNotEmpty() -> PageViewState.CONTENT
            isInitialLoading || !hasLoadedOnce -> PageViewState.LOADING
            initialError != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
}

sealed interface BookDetailsUiEvent {
    data class Error(val message: String) : BookDetailsUiEvent
}
