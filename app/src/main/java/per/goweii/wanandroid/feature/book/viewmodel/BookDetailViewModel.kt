package per.goweii.wanandroid.feature.book.viewmodel

import per.goweii.wanandroid.data.local.model.ReadRecordModel
import per.goweii.wanandroid.core.result.AppResult
import kotlinx.coroutines.job
import per.goweii.wanandroid.ui.base.BaseViewModel
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.data.repository.ReadRecordRepository
import per.goweii.wanandroid.data.repository.TutorialRecentProgress
import per.goweii.wanandroid.data.repository.TutorialRepository
import per.goweii.wanandroid.domain.model.wan.ArticleModel

/**
 * 教程详情页 ViewModel：
 * - 复用 [TutorialRepository.getTutorialArticles] 拉取 0-based 正序章节分页；
 * - 响应式订阅 [ReadRecordRepository.observeAll] 实时回显学习进度与最近阅读时间；
 * - 支持「全部 / 已学 / 未读」筛选与打开章节时持久化教程最近进度。
 */
class BookDetailViewModel(
    private val bookId: Int,
    private val tutorialRepository: TutorialRepository,
    private val readRecordRepository: ReadRecordRepository,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(BookDetailUiState())
    val uiState: StateFlow<BookDetailUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<BookDetailUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<BookDetailUiEvent> = _uiEvents.receiveAsFlow()

    private var rawArticles: List<ArticleModel> = emptyList()
    private var recordsByLink: Map<String, ReadRecordModel> = emptyMap()
    private var currentBookName: String = ""
    private var nextPage: Int = FIRST_PAGE
    private var pageJob: Job? = null
    private var lastPersistedProgress: TutorialRecentProgress? = null

    init {
        launchSafely {
            readRecordRepository.observeAll().collect { records ->
                val map = HashMap<String, ReadRecordModel>(records.size * 2)
                for (record in records) {
                    map.putIfAbsent(record.link, record)
                    val normalized = normalizeWanLink(record.link)
                    if (normalized != record.link) {
                        map.putIfAbsent(normalized, record)
                    }
                }
                recordsByLink = map
                if (rawArticles.isNotEmpty()) {
                    _uiState.update { it.copy(items = mergeWithRecords(rawArticles)) }
                    persistSnapshotFromState(_uiState.value)
                }
            }
        }
    }

    fun bindBookTitle(name: String) {
        currentBookName = name
    }

    fun loadInitialIfNeeded() {
        if (!_uiState.value.hasLoadedOnce && pageJob == null) {
            retry()
        }
    }

    fun retry() {
        launchSafely { loadPage(append = false) }
    }

    fun selectFilter(filter: BookChapterFilter) {
        _uiState.update { state ->
            if (state.filter == filter) state else state.copy(filter = filter)
        }
    }

    /** 记录用户打开某章节，同步写入本地教程进度供二楼书架展示。 */
    fun recordChapterOpen(bookName: String, entry: BookChapterEntry) {
        if (bookName.isNotBlank()) currentBookName = bookName
        persistProgress(
            state = _uiState.value,
            entry = entry,
            bookName = currentBookName.ifBlank { bookName },
        )
    }

    private fun persistSnapshotFromState(state: BookDetailUiState) {
        val lastRead = state.lastReadEntry ?: return
        persistProgress(
            state = state,
            entry = lastRead,
            bookName = currentBookName,
        )
    }

    private fun persistProgress(
        state: BookDetailUiState,
        entry: BookChapterEntry,
        bookName: String,
    ) {
        if (bookId <= 0) return
        val existing = lastPersistedProgress ?: runCatching {
            tutorialRepository.getAllProgress()[bookId]
        }.getOrNull()

        val currentTotal = state.knownTotalCount.coerceAtLeast(entry.chapterNumber)
        // 分页尚未加载完时，state.learnedCount / overallProgressPercent 只统计了已加载的前几页，
        // 不能用它覆盖已有更完整的进度（尤其是 total 相同、已学 40/40 重开后只加载 20 节的场景）。
        val resolvedTotal = maxOf(currentTotal, existing?.totalChapters ?: 0)
        val resolvedLearned = if (state.hasMore) {
            maxOf(existing?.learnedChapters ?: 0, state.learnedCount)
        } else {
            state.learnedCount
        }
        val resolvedPercent = if (state.hasMore) {
            maxOf(existing?.overallPercent ?: 0, state.overallProgressPercent)
        } else {
            state.overallProgressPercent
        }
        val completed = if (state.hasMore) {
            // 重开教程只加载首屏时，不能把已有的已完成状态降级。
            existing?.isCompleted == true
        } else {
            resolvedTotal > 0 && resolvedLearned >= resolvedTotal
        }

        val next = TutorialRecentProgress(
            tutorialId = bookId,
            tutorialName = bookName.ifBlank { existing?.tutorialName.orEmpty() },
            chapterTitle = entry.item.article.title,
            chapterUrl = entry.item.article.url,
            chapterIndex = entry.chapterNumber,
            totalChapters = resolvedTotal,
            learnedChapters = resolvedLearned,
            overallPercent = resolvedPercent,
            isCompleted = completed,
        )
        if (existing != null && hasSameProgressContent(existing, next)) {
            lastPersistedProgress = existing
            return
        }
        if (saveProgressSafely(next)) {
            lastPersistedProgress = next
        }
    }

    private fun hasSameProgressContent(
        a: TutorialRecentProgress,
        b: TutorialRecentProgress,
    ): Boolean = a.tutorialId == b.tutorialId &&
        a.tutorialName == b.tutorialName &&
        a.chapterTitle == b.chapterTitle &&
        a.chapterUrl == b.chapterUrl &&
        a.chapterIndex == b.chapterIndex &&
        a.totalChapters == b.totalChapters &&
        a.learnedChapters == b.learnedChapters &&
        a.overallPercent == b.overallPercent &&
        a.isCompleted == b.isCompleted

    private fun saveProgressSafely(progress: TutorialRecentProgress): Boolean {
        return try {
            tutorialRepository.saveRecentProgress(progress)
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun loadMoreForPageRequest(): PageResult = loadPage(append = true)

    private suspend fun loadPage(append: Boolean): PageResult = coroutineScope {
        if (bookId <= 0) {
            _uiState.update { state ->
                state.copy(
                    hasLoadedOnce = true,
                    isInitialLoading = false,
                    initialError = "无效的教程 ID",
                )
            }
            return@coroutineScope PageResult.Failure(IllegalArgumentException("Invalid bookId=$bookId"))
        }

        val before = _uiState.value
        if (append) {
            if (pageJob != null || !before.hasMore || before.items.isEmpty()) {
                return@coroutineScope PageResult.Cancelled
            }
        } else if (pageJob != null) {
            return@coroutineScope PageResult.Cancelled
        }

        val currentJob = coroutineContext.job
        val requestPage = if (append) nextPage else FIRST_PAGE
        pageJob = currentJob

        if (!append) {
            _uiState.update { state ->
                state.copy(
                    isInitialLoading = state.items.isEmpty(),
                    initialError = null,
                )
            }
        }

        try {
            val result = tutorialRepository.getTutorialArticles(chapterId = bookId, page = requestPage)
            ensureActive()
            when (result) {
                is AppResult.Success -> {
                    val page = result.data
                    nextPage = page.curPage
                    rawArticles = if (append) {
                        (rawArticles + page.data).distinctBy { it.id }
                    } else {
                        page.data
                    }
                    _uiState.update { state ->
                        val resolvedTotal = when {
                            page.total > 0 -> maxOf(page.total, rawArticles.size)
                            state.totalCount > 0 -> maxOf(state.totalCount, rawArticles.size)
                            else -> 0
                        }
                        state.copy(
                            hasLoadedOnce = true,
                            isInitialLoading = false,
                            initialError = null,
                            items = mergeWithRecords(rawArticles),
                            hasMore = !page.over,
                            totalCount = resolvedTotal,
                        )
                    }
                    persistSnapshotFromState(_uiState.value)
                    PageResult.Success(hasMore = !page.over)
                }

                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            hasLoadedOnce = true,
                            isInitialLoading = false,
                            initialError = result.message.takeIf { state.items.isEmpty() },
                        )
                    }
                    _uiEvents.trySend(BookDetailUiEvent.Error(result.message))
                    PageResult.Failure(result.throwable)
                }
            }
        } finally {
            if (pageJob === currentJob) {
                pageJob = null
                if (!currentJob.isActive) {
                    _uiState.update { it.copy(isInitialLoading = false) }
                }
            }
        }
    }

    private fun mergeWithRecords(articles: List<ArticleModel>): List<BookChapterItem> =
        articles.map { article ->
            val record = recordsByLink[article.url] ?: recordsByLink[normalizeWanLink(article.url)]
            BookChapterItem(
                article = article,
                lastReadTime = record?.lastTime ?: 0L,
                readPercent = record?.percentFloat ?: 0f,
            )
        }

    private fun normalizeWanLink(url: String): String =
        url.replace("://www.wanandroid.com", "://wanandroid.com")

    private companion object {
        const val FIRST_PAGE = 0
    }
}
