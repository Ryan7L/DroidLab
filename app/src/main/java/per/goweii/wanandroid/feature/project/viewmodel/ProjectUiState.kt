package per.goweii.wanandroid.feature.project.viewmodel

import per.goweii.wanandroid.domain.model.wan.ChapterModel

/**
 * 项目容器页 UI 状态快照。
 */
data class ProjectUiState(
    val chapters: List<ChapterModel> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
)

/**
 * 项目容器页一次性事件。
 */
sealed interface ProjectUiEvent {
    data class Error(val message: String) : ProjectUiEvent
}
