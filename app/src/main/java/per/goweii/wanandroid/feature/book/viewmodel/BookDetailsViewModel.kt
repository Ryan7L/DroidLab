package per.goweii.wanandroid.feature.book.viewmodel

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
import kotlinx.coroutines.job
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.data.repository.ReadRecordRepository
import per.goweii.wanandroid.data.repository.TutorialRepository
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.local.model.ReadRecordModel

/**
 * 教程详情页 ViewModel：
 * - 复用 [TutorialRepository.getTutorialArticles] 拉取 0-based 正序章节分页；
 * - 响应式订阅 [ReadRecordRepository.observeAll] 实时回显学习进度与最近阅读时间，彻底替代旧 `ReadRecordAddedEvent`/`ReadRecordUpdateEvent`。
 */
class BookDetailsViewModel(
    private val bookId: Int,
    private val tutorialRepository: TutorialRepository,
    private val readRecordRepository: ReadRecordRepository,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(BookDetailsUiState())
    val uiState: StateFlow<BookDetailsUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<BookDetailsUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<BookDetailsUiEvent> = _uiEvents.receiveAsFlow()

    private var rawArticles: List<ArticleModel> = emptyList()
    private var recordsByLink: Map<String, ReadRecordModel> = emptyMap()
    private var nextPage: Int = FIRST_PAGE
    private var pageJob: Job? = null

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
                }
            }
        }
    }

    fun loadInitialIfNeeded() {
        if (!_uiState.value.hasLoadedOnce && pageJob == null) {
            retry()
        }
    }

    fun retry() {
        launchSafely { loadPage(append = false) }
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
                        state.copy(
                            hasLoadedOnce = true,
                            isInitialLoading = false,
                            initialError = null,
                            items = mergeWithRecords(rawArticles),
                            hasMore = !page.over,
                        )
                    }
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
                    _uiEvents.trySend(BookDetailsUiEvent.Error(result.message))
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
