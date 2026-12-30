package per.goweii.wanandroid.feature.book.viewmodel

import per.goweii.wanandroid.data.repository.TutorialRecentProgress
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.ui.state.PageViewState

/**
 * 二楼教程书架阅读状态筛选（全部 / 在读 / 已读完）。
 */
enum class BookShelfFilter {
    ALL,
    READING,
    DONE,
}

/**
 * 教程列表页（首页二楼书架）UI 状态快照。
 */
data class BookUiState(
    val items: List<ChapterModel> = emptyList(),
    val progressByBookId: Map<Int, TutorialRecentProgress> = emptyMap(),
    val filter: BookShelfFilter = BookShelfFilter.ALL,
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

    val doneCount: Int
        get() = items.count { isBookDone(progressByBookId[it.id]) }

    val readingCount: Int
        get() = items.count { isBookReading(progressByBookId[it.id]) }

    val filteredItems: List<ChapterModel>
        get() = when (filter) {
            BookShelfFilter.ALL -> items
            BookShelfFilter.READING -> items.filter { isBookReading(progressByBookId[it.id]) }
            BookShelfFilter.DONE -> items.filter { isBookDone(progressByBookId[it.id]) }
        }

    companion object {
        fun isBookDone(progress: TutorialRecentProgress?): Boolean {
            if (progress == null) return false
            return progress.isCompleted ||
                progress.overallPercent >= 100 ||
                (progress.totalChapters > 0 && progress.learnedChapters >= progress.totalChapters)
        }

        fun isBookReading(progress: TutorialRecentProgress?): Boolean {
            if (progress == null || isBookDone(progress)) return false
            return progress.chapterIndex > 0 || progress.overallPercent > 0 || progress.learnedChapters > 0
        }
    }
}

sealed interface BookUiEvent {
    data class Error(val message: String) : BookUiEvent
}
