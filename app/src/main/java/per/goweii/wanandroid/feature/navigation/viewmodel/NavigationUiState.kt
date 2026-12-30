package per.goweii.wanandroid.feature.navigation.viewmodel

import per.goweii.wanandroid.domain.model.wan.NavigationModel
import per.goweii.wanandroid.ui.state.PageViewState

/**
 * 导航页 UI 状态快照。
 */
data class NavigationUiState(
    val items: List<NavigationModel> = emptyList(),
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

/**
 * 导航页一次性事件。
 */
sealed interface NavigationUiEvent {
    data class Error(val message: String) : NavigationUiEvent
}
