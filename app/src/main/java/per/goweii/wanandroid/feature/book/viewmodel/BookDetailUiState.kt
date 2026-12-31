package per.goweii.wanandroid.feature.book.viewmodel

import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.ui.state.PageViewState
import kotlin.math.roundToInt

/**
 * 教程章节筛选维度（全部 / 已学 / 未读）。
 */
enum class BookChapterFilter {
    ALL,
    LEARNED,
    UNREAD,
}

/**
 * 单个教程章节条目（合并服务端文章数据与 Room 本地阅读记录）。
 */
data class BookChapterItem(
    val article: ArticleModel,
    val lastReadTime: Long = 0L,
    val readPercent: Float = 0f,
) {
    val isLearned: Boolean
        get() = lastReadTime > 0L && readPercent >= LEARNED_THRESHOLD
    
    val isInProgress: Boolean
        get() = lastReadTime > 0L && !isLearned
    
    companion object {
        const val LEARNED_THRESHOLD = 0.98f
    }
}

/**
 * 带原始 1-based 章节序号的展示条目，确保切换「已学/未读」筛选时仍显示真实章节编号。
 */
data class BookChapterEntry(
    val chapterNumber: Int,
    val item: BookChapterItem,
)

/**
 * 教程详情页章节列表 UI 状态快照。
 */
data class BookDetailUiState(
    val items: List<BookChapterItem> = emptyList(),
    val filter: BookChapterFilter = BookChapterFilter.ALL,
    val isInitialLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val initialError: String? = null,
    val hasMore: Boolean = true,
    val totalCount: Int = 0,
) {
    val viewState: PageViewState
        get() = when {
            items.isNotEmpty() -> PageViewState.CONTENT
            isInitialLoading || !hasLoadedOnce -> PageViewState.LOADING
            initialError != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
    
    /** 服务端已知的全书章节总数（若接口未返回则回退为已加载章节数）。 */
    val knownTotalCount: Int
        get() = maxOf(totalCount, items.size)
    
    /** 是否已获取服务端全书总节数（用于在分页未加载完时稳定展示总数与进度）。 */
    val hasKnownTotal: Boolean
        get() = totalCount >= items.size && totalCount > 0
    
    val learnedCount: Int
        get() = items.count { it.isLearned }
    
    val unreadCount: Int
        get() = (items.size - learnedCount).coerceAtLeast(0)
    
    /**
     * 基于全书已知总节数计算的整体完成度（0..100）：
     * - 当服务端返回 `total` 时以全书总节数为分母，避免加载下一页时进度骤降；
     * - 若仍有未加载分页且服务端未给 `total`，封顶 99% 避免误报 100%。
     */
    val overallProgressPercent: Int
        get() {
            if (items.isEmpty()) return 0
            val denominator = knownTotalCount
            if (denominator <= 0) return 0
            val sum = items.sumOf { item ->
                when {
                    item.isLearned -> 1.0
                    item.lastReadTime > 0L -> item.readPercent.coerceIn(0f, 1f).toDouble()
                    else -> 0.0
                }
            }
            val percent = ((sum / denominator) * 100.0).roundToInt().coerceIn(0, 100)
            return if (hasMore && !hasKnownTotal) percent.coerceAtMost(99) else percent
        }
    
    /** 最近一次阅读过的章节（用于 Hero 卡片「上次读到第 N 节」与「继续阅读」按钮）。 */
    val lastReadEntry: BookChapterEntry?
        get() = items
            .mapIndexed { idx, item -> BookChapterEntry(chapterNumber = idx + 1, item = item) }
            .filter { it.item.lastReadTime > 0L }
            .maxByOrNull { it.item.lastReadTime }
    
    /** 当前筛选条件下的展示列表（保留真实章节号）。 */
    val filteredEntries: List<BookChapterEntry>
        get() = items
            .mapIndexed { idx, item -> BookChapterEntry(chapterNumber = idx + 1, item = item) }
            .filter { entry ->
                when (filter) {
                    BookChapterFilter.ALL -> true
                    BookChapterFilter.LEARNED -> entry.item.isLearned
                    BookChapterFilter.UNREAD -> !entry.item.isLearned
                }
            }
}

sealed interface BookDetailUiEvent {
    data class Error(val message: String) : BookDetailUiEvent
}
