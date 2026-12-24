package per.goweii.wanandroid.feature.book.viewmodel

import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.ui.state.PageViewState

/**
 * 教程列表页（首页二楼）UI 状态快照。
 */
data class BookUiState(
    val items: List<ChapterModel> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val errorMessage: String? = null,
) {
    val viewState: PageViewState
        get() = when {
            items.isNotEmpty() -> PageViewState.CONTENT
            isLoading || !hasLoadedOnce -> PageViewState.LOADING
            errorMessage != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
}

sealed interface BookUiEvent {
    data class Error(val message: String) : BookUiEvent
}
