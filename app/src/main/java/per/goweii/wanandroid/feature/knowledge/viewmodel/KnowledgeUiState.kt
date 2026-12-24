package per.goweii.wanandroid.feature.knowledge.viewmodel

import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.ui.state.PageViewState

/**
 * 知识体系目录页 UI 状态快照。
 */
data class KnowledgeUiState(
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

sealed interface KnowledgeUiEvent {
    data class Error(val message: String) : KnowledgeUiEvent
}
