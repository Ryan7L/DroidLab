package per.goweii.wanandroid.feature.explore.viewmodel

import per.goweii.wanandroid.core.config.DailyNewsPlatform
import per.goweii.wanandroid.domain.model.trending.DailyNewsModel
import per.goweii.wanandroid.ui.state.PageViewState

/**
 * 发现页（今日热榜）页面状态。
 *
 * @property platform 当前选中的顶部平台 Chip
 * @property itemsPlatform 当前 [items] 所属平台（切换平台等待快响应期间可能短暂保留上一平台内容以防闪白）
 */
data class ExploreUiState(
    val platform: DailyNewsPlatform = DailyNewsPlatform.JUEJIN,
    val itemsPlatform: DailyNewsPlatform? = null,
    val enabledPlatforms: List<DailyNewsPlatform> = DailyNewsPlatform.entries,
    val items: List<DailyNewsModel> = emptyList(),
    val isInitialLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val initialError: String? = null,
) {
    /** 供 [per.goweii.wanandroid.ui.state.MultiStateHelper] 渲染的唯一四态视图派生属性。 */
    val viewState: PageViewState
        get() = when {
            items.isNotEmpty() -> PageViewState.CONTENT
            isInitialLoading -> PageViewState.LOADING
            initialError != null -> PageViewState.ERROR
            hasLoadedOnce -> PageViewState.EMPTY
            else -> PageViewState.LOADING
        }
}

/** 发现页一次性提示事件。 */
sealed interface ExploreUiEvent {
    data class Error(val message: String) : ExploreUiEvent
}
