package per.goweii.wanandroid.ui.viewmodel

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
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.ui.paging.PageRequestController
import per.goweii.wanandroid.ui.state.PageViewState

/**
 * 通用文章分页列表 UI 状态快照（供体系、搜索、广场、问答等文章列表页共用）。
 */
data class ArticlePageUiState(
    val items: List<ArticleModel> = emptyList(),
    val isInitialLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val initialError: String? = null,
    val hasMore: Boolean = true,
    /** 正在提交的收藏目标，列表中的 isCollect 始终保留已确认的值。 */
    val collecting: Map<Int, Boolean> = emptyMap(),
) {
    val viewState: PageViewState
        get() = when {
            items.isNotEmpty() -> PageViewState.CONTENT
            isInitialLoading || !hasLoadedOnce -> PageViewState.LOADING
            initialError != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
}

/**
 * 通用文章分页列表一次性事件。
 */
sealed interface ArticlePageUiEvent {
    data class Error(val message: String, val articleId: Int? = null) : ArticlePageUiEvent
}

/**
 * 通用文章分页列表 ViewModel 基类：
 * - 同时支持 0-based（`firstPage = 0`，响应 `curPage = page + 1`）与 1-based（`firstPage = 1`，响应 `curPage = page`），
 *   下一页统一按 `page.curPage + firstPage` 推进；
 * - 委托 [PageRequestController] 管理刷新优先取消追加与游标推进，结合 [applyCollectChanges] 合并加载期收藏变更。
 */
abstract class PagedArticleViewModel(
    private val firstPage: Int,
    private val articleRepository: ArticleRepository,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(ArticlePageUiState())
    val uiState: StateFlow<ArticlePageUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<ArticlePageUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<ArticlePageUiEvent> = _uiEvents.receiveAsFlow()

    private val pager = PageRequestController(firstPage = firstPage)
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

    /** 子类按需校验参数合法性，返回非空字符串表示非法参数并直接进入 ERROR 态。 */
    protected open fun validateBeforeLoad(): String? = null

    /** 登录态变化时是否允许自动重新加载列表（搜索页在关键词为空时可重写返回 `false`）。 */
    protected open fun canAutoReloadOnAuth(): Boolean = true

    /** 子类实现具体分页数据拉取逻辑。 */
    protected abstract suspend fun fetchPage(page: Int): AppResult<PageModel<ArticleModel>>

    /** 从当前列表中移除指定文章 ID（供广场等页面响应删除事件）。 */
    protected fun removeArticleById(articleId: Int) {
        _uiState.update { state ->
            val filtered = state.items.filterNot { it.id == articleId }
            if (filtered.size == state.items.size) state else state.copy(items = filtered)
        }
    }

    /** 重置分页状态与已加载列表，并按需重新发起首屏加载（供关键词切换或筛选变更使用）。 */
    protected fun resetState(reload: Boolean) {
        pager.cancel(resetCursor = true)
        changesDuringLoad.clear()
        collectRequests.cancelAll()
        _uiState.value = ArticlePageUiState()
        if (reload) {
            retry()
        }
    }

    fun loadInitialIfNeeded() {
        if (!_uiState.value.hasLoadedOnce && !pager.isLoading) {
            retry()
        }
    }

    fun retry() {
        launchSafely { refreshForPageRequest() }
    }

    suspend fun refreshForPageRequest(): PageResult = loadPage(append = false)

    suspend fun loadMoreForPageRequest(): PageResult = loadPage(append = true)

    private suspend fun loadPage(append: Boolean): PageResult {
        val invalidReason = validateBeforeLoad()
        if (invalidReason != null) {
            _uiState.update { state ->
                state.copy(
                    hasLoadedOnce = true,
                    isInitialLoading = false,
                    initialError = invalidReason,
                )
            }
            return PageResult.Failure(IllegalArgumentException(invalidReason))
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
                            isInitialLoading = state.items.isEmpty(),
                            initialError = null,
                        )
                    }
                }
            },
            fetch = { page -> fetchPage(page) },
            nextPageOf = { page -> page.curPage + firstPage },
            hasMoreOf = { page -> !page.over },
            onSuccess = { page, isAppend ->
                val received = applyCollectChanges(page.data, changesDuringLoad)
                _uiState.update { state ->
                    state.copy(
                        hasLoadedOnce = true,
                        isInitialLoading = false,
                        initialError = null,
                        items = if (isAppend) {
                            (state.items + received).distinctBy { it.id }
                        } else {
                            received
                        },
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
                _uiEvents.trySend(ArticlePageUiEvent.Error(error.message))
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
                is AppResult.Error -> _uiEvents.trySend(ArticlePageUiEvent.Error(result.message, id))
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
        val shouldReload = canAutoReloadOnAuth() && (loggedIn || !_uiState.value.hasLoadedOnce)
        _uiState.update { state ->
            state.copy(
                items = clearArticleCollectFlags(state.items),
                collecting = emptyMap(),
                isInitialLoading = false,
            )
        }
        if (shouldReload) retry()
    }
}
