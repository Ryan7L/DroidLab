package per.goweii.wanandroid.feature.question.viewmodel

import per.goweii.wanandroid.domain.model.wan.ArticleModel

enum class PageViewState {
    LOADING,
    CONTENT,
    EMPTY,
    ERROR,
}

data class QuestionUiState(
    val items: List<ArticleModel> = emptyList(),
    val isInitialLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val initialError: String? = null,
    val hasMore: Boolean = true,
    /** 正在提交的收藏目标，列表中的 isCollect 始终保留已确认的值。 */
    val collecting: Map<Int, Boolean> = emptyMap(),
) {
    val viewState: PageViewState
        get() = when {
            items.isNotEmpty() -> PageViewState.CONTENT
            isInitialLoading || !hasLoadedOnce -> PageViewState.LOADING
            initialError != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
}

sealed interface QuestionUiEvent {
    data class Error(val message: String, val articleId: Int? = null) : QuestionUiEvent
}
