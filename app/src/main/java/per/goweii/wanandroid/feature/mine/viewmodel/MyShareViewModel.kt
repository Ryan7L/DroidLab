package per.goweii.wanandroid.feature.mine.viewmodel

import per.goweii.wanandroid.ui.viewmodel.ArticlePageUiState
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.data.repository.CollectionRepository
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.ui.viewmodel.ArticleCollectRequests
import kotlinx.coroutines.job
import per.goweii.wanandroid.ui.base.BaseViewModel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.paging.PageRequestController
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.ui.viewmodel.ArticlePageUiEvent
import per.goweii.wanandroid.ui.viewmodel.applyCollectChanges
import per.goweii.wanandroid.ui.viewmodel.clearArticleCollectFlags
import per.goweii.wanandroid.ui.viewmodel.targetArticleId
import per.goweii.wanandroid.ui.viewmodel.updateArticleCollectState

enum class ShareAuditFilter {
    ALL,
    PASSED,
    PENDING,
}

data class MyShareUiState(
    val items: List<ArticleModel> = emptyList(),
    val collecting: Map<Int, Boolean> = emptyMap(),
    val hasLoadedOnce: Boolean = false,
    val isInitialLoading: Boolean = false,
    val initialError: String? = null,
    val hasMore: Boolean = false,
    val totalCount: Int = 0,
    val filter: ShareAuditFilter = ShareAuditFilter.ALL,
) {
    val displayTotalCount: Int
        get() = maxOf(totalCount, items.size)

    val pendingCount: Int
        get() = items.count { it.audit == 0 }

    val passedCount: Int
        get() = items.count { it.audit != 0 }

    /** 服务端仅返回全量总数，未加载完前已审核/审核中为已加载范围统计。 */
    val isPartialStats: Boolean
        get() = hasMore && displayTotalCount > items.size

    /** 当前筛选下已加载列表为空，但服务端仍有未加载分页可继续查找。 */
    val isFilteredEmptyWithMore: Boolean
        get() = hasLoadedOnce && filter != ShareAuditFilter.ALL && filteredItems.isEmpty() && hasMore

    val filteredItems: List<ArticleModel>
        get() = when (filter) {
            ShareAuditFilter.ALL -> items
            ShareAuditFilter.PASSED -> items.filter { it.audit != 0 }
            ShareAuditFilter.PENDING -> items.filter { it.audit == 0 }
        }

    val viewState: PageViewState
        get() = when {
            isInitialLoading && items.isEmpty() -> PageViewState.LOADING
            initialError != null && items.isEmpty() -> PageViewState.ERROR
            hasLoadedOnce && filteredItems.isEmpty() -> PageViewState.EMPTY
            else -> PageViewState.CONTENT
        }
}

/**
 * 我的分享文章列表 ViewModel（1-based 分页 + 审核状态筛选 + 收藏防抖回滚 + 删除 + `AppEventBus` 跨页同步）。
 */
class MyShareViewModel(
    private val collectionRepository: CollectionRepository,
    private val articleRepository: ArticleRepository,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(MyShareUiState())
    val uiState: StateFlow<MyShareUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<ArticlePageUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<ArticlePageUiEvent> = _uiEvents.receiveAsFlow()

    private val pager = PageRequestController(firstPage = FIRST_PAGE)
    private val collectRequests = ArticleCollectRequests(articleRepository) { pending ->
        _uiState.update { it.copy(collecting = pending) }
    }
    private val changesDuringLoad = mutableMapOf<Int, Boolean>()

    init {
        launchSafely {
            eventBus.events.collect { event ->
                when (event) {
                    is AppEvent.ArticleCollectChanged -> {
                        updateCollection(event.targetArticleId(), event.collected)
                    }

                    AppEvent.ArticleShared -> retry()

                    is AppEvent.ArticleDeleted -> {
                        if (event.articleId <= 0) {
                            retry()
                        } else {
                            removeArticleById(event.articleId)
                        }
                    }

                    is AppEvent.AuthStateChanged -> onAuthChanged(event.isLoggedIn)
                    else -> Unit
                }
            }
        }
    }

    fun loadInitialIfNeeded() {
        if (!_uiState.value.hasLoadedOnce && !pager.isLoading) {
            retry()
        }
    }

    fun setFilter(filter: ShareAuditFilter) {
        _uiState.update { if (it.filter == filter) it else it.copy(filter = filter) }
    }

    fun retry() {
        launchSafely { refreshForPageRequest() }
    }

    fun loadMore() {
        launchSafely { loadMoreForPageRequest() }
    }

    suspend fun refreshForPageRequest(): PageResult = loadPage(append = false)

    suspend fun loadMoreForPageRequest(): PageResult = loadPage(append = true)

    fun toggleCollect(article: ArticleModel, targetCollect: Boolean) {
        val id = article.id
        launchSafely {
            val result = collectRequests.submit(id, targetCollect) ?: return@launchSafely
            when (result) {
                is AppResult.Success -> updateCollection(id, targetCollect)
                is AppResult.Error -> _uiEvents.trySend(ArticlePageUiEvent.Error(result.message, id))
            }
        }
    }

    fun deleteShare(article: ArticleModel) {
        launchSafely {
            when (val result = collectionRepository.deleteMySharedArticle(article.id)) {
                is AppResult.Success -> removeArticleById(article.id)
                is AppResult.Error -> _uiEvents.trySend(ArticlePageUiEvent.Error(result.message))
            }
        }
    }

    private fun removeArticleById(articleId: Int) {
        var shouldRefill = false
        _uiState.update { state ->
            val updated = state.items.filterNot { it.id == articleId }
            if (updated.size == state.items.size) {
                state
            } else {
                shouldRefill = updated.isEmpty() && state.hasMore
                state.copy(
                    items = updated,
                    totalCount = (state.totalCount - 1).coerceAtLeast(updated.size),
                )
            }
        }
        if (shouldRefill) {
            retry()
        }
    }

    private suspend fun loadPage(append: Boolean): PageResult = pager.execute(
        append = append,
        canAppend = {
            val state = _uiState.value
            state.hasMore && state.items.isNotEmpty()
        },
        onStart = { isAppend ->
            changesDuringLoad.clear()
            if (!isAppend) {
                _uiState.update { state ->
                    state.copy(
                        isInitialLoading = state.items.isEmpty(),
                        initialError = null,
                    )
                }
            }
        },
        fetch = { page -> collectionRepository.getMySharedArticles(page = page) },
        nextPageOf = { userPage -> userPage.shareArticles.curPage + FIRST_PAGE },
        hasMoreOf = { userPage -> !userPage.shareArticles.over },
        onSuccess = { userPage, isAppend ->
            val page = userPage.shareArticles
            val synced = applyCollectChanges(page.data, changesDuringLoad)
            _uiState.update { state ->
                val merged = if (isAppend) {
                    (state.items + synced).distinctBy { it.id }
                } else {
                    synced
                }
                state.copy(
                    items = merged,
                    hasLoadedOnce = true,
                    isInitialLoading = false,
                    initialError = null,
                    hasMore = !page.over,
                    totalCount = if (page.total > 0) page.total else merged.size,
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
            _uiEvents.trySend(ArticlePageUiEvent.Error(error.message))
        },
        onFinish = { wasActive ->
            changesDuringLoad.clear()
            if (!wasActive) {
                _uiState.update { it.copy(isInitialLoading = false) }
            }
        },
    )

    private fun updateCollection(id: Int, collected: Boolean) {
        if (pager.isLoading) changesDuringLoad[id] = collected
        _uiState.update { state ->
            val updated = updateArticleCollectState(state.items, id, collected)
            if (updated === state.items) state else state.copy(items = updated)
        }
    }

    private fun onAuthChanged(loggedIn: Boolean) {
        pager.cancel(resetCursor = true)
        changesDuringLoad.clear()
        collectRequests.cancelAll()
        _uiState.update { state ->
            state.copy(
                items = clearArticleCollectFlags(state.items),
                collecting = emptyMap(),
                isInitialLoading = false,
            )
        }
        if (loggedIn) retry()
    }

    private companion object {
        const val FIRST_PAGE = 1
    }
}
