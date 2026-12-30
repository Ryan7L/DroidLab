package per.goweii.wanandroid.feature.home.viewmodel

import per.goweii.wanandroid.domain.model.wan.UserCoinModel
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.data.repository.UserPageRepository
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
import per.goweii.wanandroid.ui.viewmodel.applyCollectChanges
import per.goweii.wanandroid.ui.viewmodel.clearArticleCollectFlags
import per.goweii.wanandroid.ui.viewmodel.targetArticleId
import per.goweii.wanandroid.ui.viewmodel.updateArticleCollectState

/** 用户主页 UI 状态（同时描述外层资料四态与内层分享文章列表态）。 */
data class UserPageUiState(
    val userId: Int = -1,
    val coinInfo: UserCoinModel? = null,
    val items: List<ArticleModel> = emptyList(),
    val isInitialLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val initialError: String? = null,
    val hasMore: Boolean = true,
    val collecting: Map<Int, Boolean> = emptyMap(),
    val totalArticleCount: Int = 0,
) {
    val outerViewState: PageViewState
        get() = when {
            coinInfo != null -> PageViewState.CONTENT
            isInitialLoading || !hasLoadedOnce -> PageViewState.LOADING
            else -> PageViewState.ERROR
        }

    val listViewState: PageViewState
        get() = if (items.isNotEmpty()) PageViewState.CONTENT else PageViewState.EMPTY
}

/** 用户主页一次性提示事件。 */
sealed interface UserPageUiEvent {
    data class Error(val message: String, val articleId: Int? = null) : UserPageUiEvent
}

/**
 * 用户分享主页 ViewModel（1-based 分页 + 收藏并发防抖 + `AppEventBus` 跨页同步）。
 */
class UserPageViewModel(
    private val userPageRepository: UserPageRepository,
    private val articleRepository: ArticleRepository,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(UserPageUiState())
    val uiState: StateFlow<UserPageUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<UserPageUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UserPageUiEvent> = _uiEvents.receiveAsFlow()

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

                    is AppEvent.AuthStateChanged -> onAuthChanged(event.isLoggedIn)
                    else -> Unit
                }
            }
        }
    }

    /** 首次绑定或 `onNewIntent` 切换用户时加载目标用户主页。 */
    fun loadUser(userId: Int) {
        val current = _uiState.value
        if (current.userId == userId && (current.hasLoadedOnce || pager.isLoading)) {
            return
        }
        pager.cancel(resetCursor = true)
        changesDuringLoad.clear()
        collectRequests.cancelAll()
        _uiState.value = UserPageUiState(userId = userId, isInitialLoading = true)
        retry()
    }

    fun retry() {
        launchSafely { refreshForPageRequest() }
    }

    suspend fun refreshForPageRequest(): PageResult = loadPage(append = false)

    suspend fun loadMoreForPageRequest(): PageResult = loadPage(append = true)

    private suspend fun loadPage(append: Boolean): PageResult {
        val targetUserId = _uiState.value.userId
        if (targetUserId < 0) {
            _uiState.update {
                it.copy(
                    hasLoadedOnce = true,
                    isInitialLoading = false,
                    initialError = "无效的用户 ID",
                )
            }
            return PageResult.Failure(IllegalArgumentException("Invalid userId=$targetUserId"))
        }

        return pager.execute(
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
                            isInitialLoading = state.coinInfo == null,
                            initialError = null,
                        )
                    }
                }
            },
            fetch = { page -> userPageRepository.getUserShareArticles(userId = targetUserId, page = page) },
            shouldCommit = { _uiState.value.userId == targetUserId },
            nextPageOf = { userPage -> userPage.shareArticles.curPage + FIRST_PAGE },
            hasMoreOf = { userPage -> !userPage.shareArticles.over },
            onSuccess = { userPage, isAppend ->
                val page = userPage.shareArticles
                val synced = applyCollectChanges(page.data, changesDuringLoad)
                _uiState.update { state ->
                    val mergedItems = if (isAppend) {
                        (state.items + synced).distinctBy { it.id }
                    } else {
                        synced
                    }
                    state.copy(
                        coinInfo = userPage.coinInfo,
                        items = mergedItems,
                        hasLoadedOnce = true,
                        isInitialLoading = false,
                        initialError = null,
                        hasMore = !page.over,
                        totalArticleCount = if (page.total > 0) page.total else mergedItems.size,
                    )
                }
            },
            onError = { error ->
                _uiState.update { state ->
                    state.copy(
                        hasLoadedOnce = true,
                        isInitialLoading = false,
                        initialError = error.message.takeIf { state.coinInfo == null },
                    )
                }
                _uiEvents.trySend(UserPageUiEvent.Error(error.message))
            },
            onFinish = { wasActive ->
                changesDuringLoad.clear()
                if (!wasActive) {
                    _uiState.update { it.copy(isInitialLoading = false) }
                }
            },
        )
    }

    fun toggleCollect(article: ArticleModel, targetCollect: Boolean) {
        val id = article.id
        launchSafely {
            val result = collectRequests.submit(id, targetCollect) ?: return@launchSafely
            when (result) {
                is AppResult.Success -> updateCollection(id, targetCollect)
                is AppResult.Error -> _uiEvents.trySend(UserPageUiEvent.Error(result.message, id))
            }
        }
    }

    private fun updateCollection(id: Int, collected: Boolean) {
        if (pager.isLoading) changesDuringLoad[id] = collected
        _uiState.update { state ->
            val updated = updateArticleCollectState(state.items, id, collected)
            if (updated === state.items) state else state.copy(items = updated)
        }
    }

    private fun onAuthChanged(loggedIn: Boolean) {
        pager.cancel(resetCursor = false)
        changesDuringLoad.clear()
        collectRequests.cancelAll()
        // 保留公开列表时沿用下一页，刷新成功后再随列表一起更新。
        val current = _uiState.value
        val shouldReload = current.userId >= 0 && (loggedIn || !current.hasLoadedOnce)
        _uiState.update { state ->
            state.copy(
                items = clearArticleCollectFlags(state.items),
                collecting = emptyMap(),
                isInitialLoading = false,
            )
        }
        if (shouldReload) retry()
    }

    private companion object {
        const val FIRST_PAGE = 1
    }
}
