package per.goweii.wanandroid.feature.mine.viewmodel

import androidx.lifecycle.viewModelScope
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
import per.goweii.wanandroid.data.repository.CollectionRepository
import per.goweii.wanandroid.domain.model.wan.CollectedArticleModel
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.state.PageViewState

/** 我的收藏-文章 Tab UI 状态。 */
data class CollectionArticleUiState(
    val items: List<CollectedArticleModel> = emptyList(),
    val isInitialLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val initialError: String? = null,
    val hasMore: Boolean = true,
    val uncollectingIds: Set<Int> = emptySet(),
) {
    val viewState: PageViewState
        get() = when {
            items.isNotEmpty() -> PageViewState.CONTENT
            isInitialLoading || !hasLoadedOnce -> PageViewState.LOADING
            initialError != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
}

/** 我的收藏-文章 Tab 一次性提示事件。 */
sealed interface CollectionArticleUiEvent {
    data class Error(val message: String, val collectId: Int? = null) : CollectionArticleUiEvent
}

/**
 * 我的收藏文章列表 ViewModel（0-based 分页 + 取消收藏防抖与回滚 + `AppEventBus` 双向同步）。
 */
class CollectionArticleViewModel(
    private val collectionRepository: CollectionRepository,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(CollectionArticleUiState())
    val uiState: StateFlow<CollectionArticleUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<CollectionArticleUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<CollectionArticleUiEvent> = _uiEvents.receiveAsFlow()

    private var nextPage: Int = FIRST_PAGE
    private var pageJob: Job? = null
    private var isLoadingMoreActive: Boolean = false
    private val uncollectJobs = SupervisorJob(viewModelScope.coroutineContext.job)

    init {
        launchSafely {
            eventBus.events.collect { event ->
                if (event is AppEvent.ArticleCollectChanged) {
                    if (event.collected) {
                        if (_uiState.value.hasLoadedOnce) {
                            retry()
                        }
                    } else {
                        val targetId = (event.originId?.takeIf { it > 0 } ?: event.articleId).toInt()
                        _uiState.update { state ->
                            val filtered = state.items.filterNot {
                                it.collectId == targetId || (it.originId > 0 && it.originId == targetId)
                            }
                            if (filtered.size == state.items.size) state else state.copy(items = filtered)
                        }
                    }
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
        launchSafely { refreshForPageRequest() }
    }

    suspend fun refreshForPageRequest(): PageResult = loadPage(append = false)

    suspend fun loadMoreForPageRequest(): PageResult = loadPage(append = true)

    fun uncollect(item: CollectedArticleModel) {
        val collectId = item.collectId
        var accepted = false
        _uiState.update { state ->
            if (collectId in state.uncollectingIds) {
                state
            } else {
                accepted = true
                state.copy(uncollectingIds = state.uncollectingIds + collectId)
            }
        }
        if (!accepted) return

        launchSafely(uncollectJobs) {
            val result = collectionRepository.uncollectFromMine(
                collectId = item.collectId,
                originId = item.originId,
            )
            ensureActive()
            _uiState.update { it.copy(uncollectingIds = it.uncollectingIds - collectId) }
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        state.copy(items = state.items.filterNot { it.collectId == collectId })
                    }
                }

                is AppResult.Error -> {
                    _uiEvents.trySend(CollectionArticleUiEvent.Error(result.message, collectId))
                }
            }
        }
    }

    private suspend fun loadPage(append: Boolean): PageResult = coroutineScope {
        val before = _uiState.value
        if (append) {
            if (pageJob != null || !before.hasMore || before.items.isEmpty()) {
                return@coroutineScope PageResult.Cancelled
            }
        } else if (pageJob != null) {
            if (isLoadingMoreActive) {
                pageJob?.cancel()
                pageJob = null
                isLoadingMoreActive = false
            } else {
                return@coroutineScope PageResult.Cancelled
            }
        }

        val currentJob = coroutineContext.job
        val requestPage = if (append) nextPage else FIRST_PAGE
        pageJob = currentJob
        isLoadingMoreActive = append

        if (!append) {
            _uiState.update { state ->
                state.copy(
                    isInitialLoading = state.items.isEmpty(),
                    initialError = null,
                )
            }
        }

        try {
            val result = collectionRepository.getCollectedArticles(page = requestPage)
            ensureActive()
            when (result) {
                is AppResult.Success -> {
                    val page = result.data
                    nextPage = page.curPage
                    _uiState.update { state ->
                        val merged = if (append) {
                            (state.items + page.data).distinctBy { it.collectId }
                        } else {
                            page.data
                        }
                        state.copy(
                            items = merged,
                            hasLoadedOnce = true,
                            isInitialLoading = false,
                            initialError = null,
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
                    _uiEvents.trySend(CollectionArticleUiEvent.Error(result.message))
                    PageResult.Failure(result.throwable)
                }
            }
        } finally {
            if (pageJob === currentJob) {
                pageJob = null
                isLoadingMoreActive = false
                if (!currentJob.isActive) {
                    _uiState.update { it.copy(isInitialLoading = false) }
                }
            }
        }
    }

    private companion object {
        const val FIRST_PAGE = 0
    }
}
