package per.goweii.wanandroid.feature.home.viewmodel

import androidx.lifecycle.viewModelScope
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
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
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.UserPageRepository
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.UserCoinModel
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.state.PageViewState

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

    private var nextPage: Int = FIRST_PAGE
    private var pageJob: Job? = null
    private var isLoadingMoreActive: Boolean = false
    private val collectJobs = SupervisorJob(viewModelScope.coroutineContext.job)
    private val changesDuringLoad = mutableMapOf<Int, Boolean>()

    init {
        launchSafely {
            eventBus.events.collect { event ->
                when (event) {
                    is AppEvent.ArticleCollectChanged -> {
                        val id = event.originId?.takeIf { it > 0 } ?: event.articleId
                        updateCollection(id.toInt(), event.collected)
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
        if (current.userId == userId && (current.hasLoadedOnce || pageJob != null)) {
            return
        }
        pageJob?.cancel()
        pageJob = null
        isLoadingMoreActive = false
        changesDuringLoad.clear()
        nextPage = FIRST_PAGE
        _uiState.value = UserPageUiState(userId = userId, isInitialLoading = true)
        retry()
    }

    fun retry() {
        launchSafely { refreshForPageRequest() }
    }

    suspend fun refreshForPageRequest(): PageResult = loadPage(append = false)

    suspend fun loadMoreForPageRequest(): PageResult = loadPage(append = true)

    private suspend fun loadPage(append: Boolean): PageResult = coroutineScope {
        val targetUserId = _uiState.value.userId
        if (targetUserId < 0) {
            _uiState.update {
                it.copy(
                    hasLoadedOnce = true,
                    isInitialLoading = false,
                    initialError = "无效的用户 ID",
                )
            }
            return@coroutineScope PageResult.Failure(IllegalArgumentException("Invalid userId=$targetUserId"))
        }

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
        changesDuringLoad.clear()

        if (!append) {
            _uiState.update { state ->
                state.copy(
                    isInitialLoading = state.coinInfo == null,
                    initialError = null,
                )
            }
        }

        try {
            val result = userPageRepository.getUserShareArticles(userId = targetUserId, page = requestPage)
            ensureActive()
            if (_uiState.value.userId != targetUserId) {
                return@coroutineScope PageResult.Cancelled
            }
            when (result) {
                is AppResult.Success -> {
                    val userPage = result.data
                    val page = userPage.shareArticles
                    val synced = if (changesDuringLoad.isEmpty()) {
                        page.data
                    } else {
                        page.data.map { item ->
                            val changed = changesDuringLoad[item.id]
                            if (changed != null && changed != item.isCollect) {
                                item.copy(isCollect = changed)
                            } else {
                                item
                            }
                        }
                    }
                    nextPage = page.curPage + FIRST_PAGE
                    _uiState.update { state ->
                        val mergedItems = if (append) {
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
                        )
                    }
                    PageResult.Success(hasMore = !page.over)
                }

                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            hasLoadedOnce = true,
                            isInitialLoading = false,
                            initialError = result.message.takeIf { state.coinInfo == null },
                        )
                    }
                    _uiEvents.trySend(UserPageUiEvent.Error(result.message))
                    PageResult.Failure(result.throwable)
                }
            }
        } finally {
            if (pageJob === currentJob) {
                pageJob = null
                isLoadingMoreActive = false
                changesDuringLoad.clear()
                if (!currentJob.isActive) {
                    _uiState.update { it.copy(isInitialLoading = false) }
                }
            }
        }
    }

    fun toggleCollect(article: ArticleModel, targetCollect: Boolean) {
        val id = article.id
        var accepted = false
        _uiState.update { state ->
            if (id in state.collecting) {
                state
            } else {
                accepted = true
                state.copy(collecting = state.collecting + (id to targetCollect))
            }
        }
        if (!accepted) return

        launchSafely(collectJobs) {
            val result = if (targetCollect) {
                articleRepository.collectArticle(id)
            } else {
                articleRepository.uncollectArticle(id)
            }
            ensureActive()
            _uiState.update { it.copy(collecting = it.collecting - id) }
            when (result) {
                is AppResult.Success -> updateCollection(id, targetCollect)
                is AppResult.Error -> _uiEvents.trySend(UserPageUiEvent.Error(result.message, id))
            }
        }
    }

    private fun updateCollection(id: Int, collected: Boolean) {
        if (pageJob != null) changesDuringLoad[id] = collected
        _uiState.update { state ->
            val index = state.items.indexOfFirst { it.id == id && it.isCollect != collected }
            if (index < 0) {
                state
            } else {
                val updated = state.items.toMutableList()
                updated[index] = state.items[index].copy(isCollect = collected)
                state.copy(items = updated)
            }
        }
    }

    private fun onAuthChanged(loggedIn: Boolean) {
        pageJob?.cancel()
        pageJob = null
        isLoadingMoreActive = false
        collectJobs.cancelChildren()
        // 保留公开列表时沿用下一页，刷新成功后再随列表一起更新。
        val current = _uiState.value
        val shouldReload = current.userId >= 0 && (loggedIn || !current.hasLoadedOnce)
        _uiState.update { state ->
            state.copy(
                items = state.items.map { if (it.isCollect) it.copy(isCollect = false) else it },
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
