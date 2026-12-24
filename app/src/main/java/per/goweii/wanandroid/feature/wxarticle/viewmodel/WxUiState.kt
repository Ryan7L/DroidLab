package per.goweii.wanandroid.feature.wxarticle.viewmodel

import per.goweii.wanandroid.domain.model.wan.ChapterModel

/**
 * 公众号容器页 UI 状态快照。
 */
data class WxUiState(
    val chapters: List<ChapterModel> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
)

/**
 * 公众号容器页一次性事件。
 */
sealed interface WxUiEvent {
    data class Error(val message: String) : WxUiEvent
}
