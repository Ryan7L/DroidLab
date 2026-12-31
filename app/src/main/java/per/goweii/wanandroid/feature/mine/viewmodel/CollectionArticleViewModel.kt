package per.goweii.wanandroid.feature.mine.viewmodel

import per.goweii.wanandroid.domain.model.wan.CollectedArticleModel
import per.goweii.wanandroid.data.repository.CollectionRepository
import per.goweii.wanandroid.ui.base.BaseViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import per.goweii.wanandroid.core.auth.AuthState
import per.goweii.wanandroid.core.auth.sessionChanges
import kotlinx.coroutines.coroutineScope
import androidx.lifecycle.viewModelScope
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.paging.PageRequestController
import per.goweii.wanandroid.ui.state.PageViewState

/** 我的收藏-文章 Tab UI 状态。 */
data class CollectionArticleUiState(
    val items: List<CollectedArticleModel> = emptyList(),
    val totalCount: Int = 0,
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

    private val auth = collectionRepository.authState
    private val _uiState = MutableStateFlow(CollectionArticleUiState(hasLoadedOnce = auth.value is AuthState.LoggedOut))
    val uiState: StateFlow<CollectionArticleUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<CollectionArticleUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<CollectionArticleUiEvent> = _uiEvents.receiveAsFlow()

    private val pager = PageRequestController(firstPage = FIRST_PAGE)
    private val uncollectJobs = SupervisorJob(viewModelScope.coroutineContext.job)

    private var requested = false

    init {
        launchSafely {
            auth.sessionChanges().collect { loggedIn ->
                pager.cancel(resetCursor = true)
                uncollectJobs.cancelChildren()
                _uiState.value = CollectionArticleUiState(hasLoadedOnce = !loggedIn)
                if (loggedIn && requested) retry()
            }
        }
        launchSafely {
            eventBus.events.collect { event ->
                if (event is AppEvent.ArticleCollectChanged) {
                    if (event.collected) {
                        if (_uiState.value.hasLoadedOnce) {
                            retry()
                        }
                    } else {
                        val originId = event.originId?.takeIf { it > 0 }?.toInt()
                        val articleId = event.articleId.toInt()
                        val collectId = event.collectId?.takeIf { it > 0 }?.toInt()
                        when {
                            originId != null -> removeCollectedArticle(
                                collectId = null,
                                originId = originId,
                            )

                            collectId != null -> removeCollectedArticle(
                                collectId = collectId,
                                originId = null,
                            )

                            else -> removeCollectedArticle(
                                collectId = null,
                                originId = articleId,
                            )
                        }
                    }
                }
            }
        }
    }

    fun loadInitialIfNeeded() {
        requested = true
        if (!_uiState.value.hasLoadedOnce && !pager.isLoading) {
            retry()
        }
    }

    fun retry() {
        requested = true
        if (auth.value !is AuthState.LoggedIn) return
        launchSafely { refreshForPageRequest() }
    }

    suspend fun refreshForPageRequest(): PageResult = loadPage(append = false)

    suspend fun loadMoreForPageRequest(): PageResult = loadPage(append = true)

    fun uncollect(item: CollectedArticleModel) {
        if (auth.value !is AuthState.LoggedIn) return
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
                    removeCollectedArticle(
                        collectId = collectId,
                        originId = item.originId.takeIf { it > 0 },
                    )
                }

                is AppResult.Error -> {
                    _uiEvents.trySend(CollectionArticleUiEvent.Error(result.message, collectId))
                }
            }
        }
    }

    private fun removeCollectedArticle(collectId: Int?, originId: Int?) {
        var shouldRefill = false
        _uiState.update { state ->
            val filtered = state.items.filterNot { item ->
                (collectId != null && item.collectId == collectId) ||
                    (originId != null && originId > 0 && item.originId == originId)
            }
            if (filtered.size == state.items.size) {
                state
            } else {
                shouldRefill = filtered.isEmpty() && state.hasMore
                state.copy(
                    items = filtered,
                    totalCount = (state.totalCount - 1).coerceAtLeast(filtered.size),
                )
            }
        }
        if (shouldRefill) {
            retry()
        }
    }

    private suspend fun loadPage(append: Boolean): PageResult {
        requested = true
        if (auth.value !is AuthState.LoggedIn) return PageResult.Success(hasMore = false)
        return requestPage(append)
    }

    private suspend fun requestPage(append: Boolean): PageResult = pager.execute(
        append = append,
        canAppend = {
            val state = _uiState.value
            state.hasMore && state.items.isNotEmpty()
        },
        onStart = { isAppend ->
            if (!isAppend) {
                _uiState.update { state ->
                    state.copy(
                        isInitialLoading = state.items.isEmpty(),
                        initialError = null,
                    )
                }
            }
        },
        fetch = { page -> collectionRepository.getCollectedArticles(page = page) },
        nextPageOf = { page -> page.curPage },
        hasMoreOf = { page -> !page.over },
        onSuccess = { page, isAppend ->
            _uiState.update { state ->
                val merged = if (isAppend) {
                    (state.items + page.data).distinctBy { it.collectId }
                } else {
                    page.data
                }
                state.copy(
                    items = merged,
                    totalCount = page.total.coerceAtLeast(merged.size),
                    hasLoadedOnce = true,
                    isInitialLoading = false,
                    initialError = null,
                    hasMore = !page.over,
                )
            }
        },
        onError = { error ->
            _uiState.update { state ->
                state.copy(
                    hasLoadedOnce = true,
                    isInitialLoading = false,
                    initialError = error.message.takeIf { state.items.isEmpty() },
                )
            }
            _uiEvents.trySend(CollectionArticleUiEvent.Error(error.message))
        },
        onFinish = { wasActive ->
            if (!wasActive) {
                _uiState.update { it.copy(isInitialLoading = false) }
            }
        },
    )

    private companion object {
        const val FIRST_PAGE = 0
    }
}
