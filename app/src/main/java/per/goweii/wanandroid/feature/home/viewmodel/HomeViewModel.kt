package per.goweii.wanandroid.feature.home.viewmodel

import androidx.lifecycle.viewModelScope
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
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
import per.goweii.wanandroid.data.repository.HomeRepository
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.BannerModel
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.state.PageViewState

/** 首页 UI 状态快照（涵盖轮播图、置顶文章、分页文章、设置开关与收藏并发状态）。 */
data class HomeUiState(
    val banners: List<BannerModel> = emptyList(),
    val showBanner: Boolean = true,
    val showTop: Boolean = true,
    val topArticles: List<ArticleModel> = emptyList(),
    val articles: List<ArticleModel> = emptyList(),
    val isInitialLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val initialError: String? = null,
    val hasMore: Boolean = true,
    val collecting: Map<Int, Boolean> = emptyMap(),
) {
    /** 合并展示列表：开启置顶开关时置顶文章排在最前，按 `(id, isTop)` 保持唯一。 */
    val displayArticles: List<ArticleModel>
        get() = if (showTop && topArticles.isNotEmpty()) {
            topArticles + articles
        } else {
            articles
        }

    val hasVisibleBanner: Boolean
        get() = showBanner && banners.isNotEmpty()

    val viewState: PageViewState
        get() = when {
            displayArticles.isNotEmpty() || hasVisibleBanner -> PageViewState.CONTENT
            isInitialLoading || !hasLoadedOnce -> PageViewState.LOADING
            initialError != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
}

/** 首页一次性提示事件。 */
sealed interface HomeUiEvent {
    data class Error(val message: String, val articleId: Int? = null) : HomeUiEvent
}

/**
 * 首页 ViewModel：
 * - 并发编排双源轮播图（[HomeRepository.getBanners]）、置顶文章与 0-based 文章分页；
 * - 统一处理刷新取消加载更多、收藏防抖与失败回滚、加载期收藏合并、`AppEventBus` 跨页同步及设置开关动态响应。
 */
class HomeViewModel(
    private val homeRepository: HomeRepository,
    private val articleRepository: ArticleRepository,
    private val showBannerProvider: () -> Boolean = { true },
    private val showTopProvider: () -> Boolean = { true },
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(
        HomeUiState(
            showBanner = showBannerProvider(),
            showTop = showTopProvider(),
        ),
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<HomeUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<HomeUiEvent> = _uiEvents.receiveAsFlow()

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

                    is AppEvent.HomeSettingChanged -> onSettingChanged(
                        showTopChanged = event.showTopChanged,
                        showBannerChanged = event.showBannerChanged,
                    )

                    else -> Unit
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

    suspend fun refreshForPageRequest(): PageResult = coroutineScope {
        if (pageJob != null) {
            if (isLoadingMoreActive) {
                pageJob?.cancel()
                pageJob = null
                isLoadingMoreActive = false
            } else {
                return@coroutineScope PageResult.Cancelled
            }
        }

        val currentJob = coroutineContext.job
        pageJob = currentJob
        isLoadingMoreActive = false
        changesDuringLoad.clear()

        val showBanner = showBannerProvider()
        val showTop = showTopProvider()
        _uiState.update { state ->
            state.copy(
                showBanner = showBanner,
                showTop = showTop,
                isInitialLoading = state.displayArticles.isEmpty() && !state.hasVisibleBanner,
                initialError = null,
            )
        }

        try {
            val bannerDeferred = if (showBanner) async { homeRepository.getBanners() } else null
            val topDeferred = if (showTop) async { homeRepository.getTopArticles() } else null
            val articlesDeferred = async { homeRepository.getArticles(FIRST_PAGE) }

            val bannerResult = bannerDeferred?.await()
            val topResult = topDeferred?.await()
            val articlesResult = articlesDeferred.await()
            ensureActive()

            val newBanners = (bannerResult as? AppResult.Success)?.data
            val newTops = (topResult as? AppResult.Success)?.data?.let(::applyPendingCollectChanges)
            val articlesPage = (articlesResult as? AppResult.Success)?.data
            val newArticles = articlesPage?.data?.let(::applyPendingCollectChanges)

            val anySucceeded = newBanners != null || newTops != null || newArticles != null
            if (articlesPage != null) {
                nextPage = articlesPage.curPage
            }

            if (anySucceeded) {
                _uiState.update { state ->
                    state.copy(
                        banners = newBanners ?: state.banners,
                        topArticles = newTops ?: state.topArticles,
                        articles = newArticles ?: state.articles,
                        hasLoadedOnce = true,
                        isInitialLoading = false,
                        initialError = null,
                        hasMore = articlesPage?.let { !it.over } ?: state.hasMore,
                    )
                }
                if (articlesResult is AppResult.Error) {
                    _uiEvents.trySend(HomeUiEvent.Error(articlesResult.message))
                    PageResult.Failure(articlesResult.throwable)
                } else {
                    PageResult.Success(hasMore = articlesPage?.let { !it.over } ?: true)
                }
            } else {
                val primaryError = (articlesResult as? AppResult.Error)
                    ?: (topResult as? AppResult.Error)
                    ?: (bannerResult as? AppResult.Error)
                val message = primaryError?.message ?: "首页加载失败"
                _uiState.update { state ->
                    state.copy(
                        hasLoadedOnce = true,
                        isInitialLoading = false,
                        initialError = message.takeIf { state.displayArticles.isEmpty() && !state.hasVisibleBanner },
                    )
                }
                _uiEvents.trySend(HomeUiEvent.Error(message))
                PageResult.Failure(primaryError?.throwable)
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

    suspend fun loadMoreForPageRequest(): PageResult = coroutineScope {
        val before = _uiState.value
        if (pageJob != null || !before.hasMore || before.articles.isEmpty()) {
            return@coroutineScope PageResult.Cancelled
        }

        val currentJob = coroutineContext.job
        pageJob = currentJob
        isLoadingMoreActive = true
        changesDuringLoad.clear()

        try {
            val result = homeRepository.getArticles(nextPage)
            ensureActive()
            when (result) {
                is AppResult.Success -> {
                    val page = result.data
                    val synced = applyPendingCollectChanges(page.data)
                    nextPage = page.curPage
                    _uiState.update { state ->
                        state.copy(
                            articles = (state.articles + synced).distinctBy { it.id },
                            hasMore = !page.over,
                        )
                    }
                    PageResult.Success(hasMore = !page.over)
                }

                is AppResult.Error -> {
                    _uiEvents.trySend(HomeUiEvent.Error(result.message))
                    PageResult.Failure(result.throwable)
                }
            }
        } finally {
            if (pageJob === currentJob) {
                pageJob = null
                isLoadingMoreActive = false
                changesDuringLoad.clear()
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
                is AppResult.Error -> _uiEvents.trySend(HomeUiEvent.Error(result.message, id))
            }
        }
    }

    private fun onSettingChanged(showTopChanged: Boolean, showBannerChanged: Boolean) {
        val showTop = showTopProvider()
        val showBanner = showBannerProvider()
        _uiState.update { it.copy(showTop = showTop, showBanner = showBanner) }
        if (showTopChanged && showTop) {
            launchSafely {
                when (val result = homeRepository.getTopArticles()) {
                    is AppResult.Success -> _uiState.update { it.copy(topArticles = result.data) }
                    is AppResult.Error -> Unit
                }
            }
        }
        if (showBannerChanged && showBanner) {
            launchSafely {
                when (val result = homeRepository.getBanners()) {
                    is AppResult.Success -> _uiState.update { it.copy(banners = result.data) }
                    is AppResult.Error -> Unit
                }
            }
        }
    }

    private fun applyPendingCollectChanges(list: List<ArticleModel>): List<ArticleModel> {
        if (changesDuringLoad.isEmpty()) return list
        return list.map { item ->
            val changed = changesDuringLoad[item.id]
            if (changed != null && changed != item.isCollect) {
                item.copy(isCollect = changed)
            } else {
                item
            }
        }
    }

    private fun updateCollection(id: Int, collected: Boolean) {
        if (pageJob != null) changesDuringLoad[id] = collected
        _uiState.update { state ->
            val topChanged = state.topArticles.any { it.id == id && it.isCollect != collected }
            val listChanged = state.articles.any { it.id == id && it.isCollect != collected }
            if (!topChanged && !listChanged) {
                state
            } else {
                state.copy(
                    topArticles = if (topChanged) {
                        state.topArticles.map { if (it.id == id) it.copy(isCollect = collected) else it }
                    } else {
                        state.topArticles
                    },
                    articles = if (listChanged) {
                        state.articles.map { if (it.id == id) it.copy(isCollect = collected) else it }
                    } else {
                        state.articles
                    },
                )
            }
        }
    }

    private fun onAuthChanged(loggedIn: Boolean) {
        pageJob?.cancel()
        pageJob = null
        isLoadingMoreActive = false
        collectJobs.cancelChildren()
        // 保留公开列表时沿用下一页，刷新成功后再随列表一起更新。
        val shouldReload = loggedIn || !_uiState.value.hasLoadedOnce
        _uiState.update { state ->
            state.copy(
                topArticles = state.topArticles.map { if (it.isCollect) it.copy(isCollect = false) else it },
                articles = state.articles.map { if (it.isCollect) it.copy(isCollect = false) else it },
                collecting = emptyMap(),
                isInitialLoading = false,
            )
        }
        if (shouldReload) retry()
    }

    private companion object {
        const val FIRST_PAGE = 0
    }
}
