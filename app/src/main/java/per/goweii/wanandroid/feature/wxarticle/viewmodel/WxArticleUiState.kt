package per.goweii.wanandroid.feature.wxarticle.viewmodel

import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.ui.state.PageViewState

/**
 * 公众号文章分页列表 UI 状态快照。
 */
data class WxArticleUiState(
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

/**
 * 公众号文章分页列表一次性事件。
 */
sealed interface WxArticleUiEvent {
    data class Error(val message: String, val articleId: Int? = null) : WxArticleUiEvent
}
