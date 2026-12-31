package per.goweii.wanandroid.feature.home.viewmodel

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
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.HomeRepository
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.BannerModel
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.ui.viewmodel.ArticleCollectRequests
import per.goweii.wanandroid.ui.viewmodel.applyCollectChanges
import per.goweii.wanandroid.ui.viewmodel.clearArticleCollectFlags
import per.goweii.wanandroid.ui.viewmodel.targetArticleId
import per.goweii.wanandroid.ui.viewmodel.updateArticleCollectState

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
    /** 仅在置顶/普通文章或开关变更时重建的缓存展示列表，避免每次状态读取或收藏中状态切换时重复拼接。 */
    val displayArticles: List<ArticleModel> = buildDisplayArticles(showTop, topArticles, articles),
) {
    val hasVisibleBanner: Boolean
        get() = showBanner && banners.isNotEmpty()
    
    private val hasVisibleArticles: Boolean
        get() = articles.isNotEmpty() || (showTop && topArticles.isNotEmpty())
    
    val viewState: PageViewState
        get() = when {
            hasVisibleArticles || hasVisibleBanner -> PageViewState.CONTENT
            isInitialLoading || !hasLoadedOnce -> PageViewState.LOADING
            initialError != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
    
    /** 更新状态并按引用判断是否需要重建 [displayArticles]。 */
    fun copyWithDisplay(
        banners: List<BannerModel> = this.banners,
        showBanner: Boolean = this.showBanner,
        showTop: Boolean = this.showTop,
        topArticles: List<ArticleModel> = this.topArticles,
        articles: List<ArticleModel> = this.articles,
        isInitialLoading: Boolean = this.isInitialLoading,
        hasLoadedOnce: Boolean = this.hasLoadedOnce,
        initialError: String? = this.initialError,
        hasMore: Boolean = this.hasMore,
        collecting: Map<Int, Boolean> = this.collecting,
    ): HomeUiState {
        val listChanged = showTop != this.showTop ||
                topArticles !== this.topArticles ||
                articles !== this.articles
        return copy(
            banners = banners,
            showBanner = showBanner,
            showTop = showTop,
            topArticles = topArticles,
            articles = articles,
            isInitialLoading = isInitialLoading,
            hasLoadedOnce = hasLoadedOnce,
            initialError = initialError,
            hasMore = hasMore,
            collecting = collecting,
            displayArticles = if (listChanged) {
                buildDisplayArticles(showTop, topArticles, articles)
            } else {
                this.displayArticles
            },
        )
    }
    
    companion object {
        fun buildDisplayArticles(
            showTop: Boolean,
            topArticles: List<ArticleModel>,
            articles: List<ArticleModel>,
        ): List<ArticleModel> = if (showTop && topArticles.isNotEmpty()) {
            ArrayList<ArticleModel>(topArticles.size + articles.size).apply {
                addAll(topArticles)
                addAll(articles)
            }
        } else {
            articles
        }
    }
}

/** 首页一次性提示事件。 */
sealed interface HomeUiEvent {
    data class Error(val message: String, val articleId: Int? = null) : HomeUiEvent
}

/**
 * 首页 ViewModel：
 * - 普通文章与轮播/置顶并发发起，普通文章返回后立即上屏，轮播与置顶按刷新轮次异步补充不阻塞首屏；
 * - 缓存 `displayArticles` 避免列表重复拼接与收藏态切换时的多余分配；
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
    private var refreshGeneration: Long = 0L
    private var bannerJob: Job? = null
    private var topJob: Job? = null
    private val collectRequests = ArticleCollectRequests(articleRepository) { pending ->
        _uiState.update { it.copyWithDisplay(collecting = pending) }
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
        val generation = ++refreshGeneration
        cancelAuxiliaryRefreshJobs()
        pageJob = currentJob
        isLoadingMoreActive = false
        changesDuringLoad.clear()
        
        val showBanner = showBannerProvider()
        val showTop = showTopProvider()
        _uiState.update { state ->
            state.copyWithDisplay(
                showBanner = showBanner,
                showTop = showTop,
                isInitialLoading = state.displayArticles.isEmpty() && !state.hasVisibleBanner,
                initialError = null,
            )
        }
        
        // 轮播与置顶独立异步回填，按 generation 校验刷新轮次，不阻塞普通文章首屏展示。
        if (showBanner) {
            bannerJob = launchSafely {
                val bannerResult = homeRepository.getBanners()
                if (generation != refreshGeneration) return@launchSafely
                val newBanners = (bannerResult as? AppResult.Success)?.data ?: return@launchSafely
                _uiState.update { state ->
                    state.copyWithDisplay(
                        banners = newBanners,
                        isInitialLoading = if (newBanners.isNotEmpty() && state.showBanner) false else state.isInitialLoading,
                        initialError = if (newBanners.isNotEmpty() && state.showBanner) null else state.initialError,
                    )
                }
            }
        }
        if (showTop) {
            topJob = launchSafely {
                try {
                    val topResult = homeRepository.getTopArticles()
                    if (generation != refreshGeneration) return@launchSafely
                    val newTops =
                        (topResult as? AppResult.Success)?.data?.let(::applyPendingCollectChanges)
                            ?: return@launchSafely
                    _uiState.update { state ->
                        state.copyWithDisplay(
                            topArticles = newTops,
                            isInitialLoading = if (newTops.isNotEmpty() && state.showTop) false else state.isInitialLoading,
                            initialError = if (newTops.isNotEmpty() && state.showTop) null else state.initialError,
                        )
                    }
                } finally {
                    if (generation == refreshGeneration && pageJob == null) {
                        changesDuringLoad.clear()
                    }
                }
            }
        }
        
        try {
            val articlesResult = homeRepository.getArticles(FIRST_PAGE)
            ensureActive()
            if (generation != refreshGeneration) {
                return@coroutineScope PageResult.Cancelled
            }
            
            val articlesPage = (articlesResult as? AppResult.Success)?.data
            val newArticles = articlesPage?.data?.let(::applyPendingCollectChanges)
            val error = articlesResult as? AppResult.Error
            if (articlesPage != null) nextPage = articlesPage.curPage
            
            _uiState.update { state ->
                val merged = state.copyWithDisplay(
                    articles = newArticles ?: state.articles,
                    hasLoadedOnce = true,
                    isInitialLoading = false,
                    initialError = null,
                    hasMore = articlesPage?.let { !it.over } ?: state.hasMore,
                )
                // 辅助接口返回空集合不代表页面有内容，保留旧列表时也不应整页报错。
                if (error != null && merged.displayArticles.isEmpty() && !merged.hasVisibleBanner) {
                    merged.copyWithDisplay(initialError = error.message)
                } else {
                    merged
                }
            }
            if (error != null) {
                _uiEvents.trySend(HomeUiEvent.Error(error.message))
                PageResult.Failure(error.throwable)
            } else {
                PageResult.Success(hasMore = _uiState.value.hasMore)
            }
        } finally {
            if (pageJob === currentJob) {
                pageJob = null
                isLoadingMoreActive = false
                if (topJob?.isActive != true) {
                    changesDuringLoad.clear()
                }
                if (!currentJob.isActive) {
                    _uiState.update { it.copyWithDisplay(isInitialLoading = false) }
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
        if (topJob?.isActive != true) {
            changesDuringLoad.clear()
        }
        
        try {
            val result = homeRepository.getArticles(nextPage)
            ensureActive()
            when (result) {
                is AppResult.Success -> {
                    val page = result.data
                    val synced = applyPendingCollectChanges(page.data)
                    nextPage = page.curPage
                    _uiState.update { state ->
                        state.copyWithDisplay(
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
                if (topJob?.isActive != true) {
                    changesDuringLoad.clear()
                }
            }
        }
    }
    
    fun toggleCollect(article: ArticleModel, targetCollect: Boolean) {
        val id = article.id
        launchSafely {
            val result = collectRequests.submit(id, targetCollect) ?: return@launchSafely
            when (result) {
                is AppResult.Success -> updateCollection(id, targetCollect)
                is AppResult.Error -> _uiEvents.trySend(HomeUiEvent.Error(result.message, id))
            }
        }
    }
    
    private fun onSettingChanged(showTopChanged: Boolean, showBannerChanged: Boolean) {
        val showTop = showTopProvider()
        val showBanner = showBannerProvider()
        val generation = refreshGeneration
        _uiState.update { it.copyWithDisplay(showTop = showTop, showBanner = showBanner) }
        if (showTopChanged && showTop) {
            topJob?.cancel()
            topJob = launchSafely {
                val result = homeRepository.getTopArticles()
                if (generation != refreshGeneration) return@launchSafely
                if (result is AppResult.Success) {
                    _uiState.update { it.copyWithDisplay(topArticles = result.data) }
                }
            }
        }
        if (showBannerChanged && showBanner) {
            bannerJob?.cancel()
            bannerJob = launchSafely {
                val result = homeRepository.getBanners()
                if (generation != refreshGeneration) return@launchSafely
                if (result is AppResult.Success) {
                    _uiState.update { it.copyWithDisplay(banners = result.data) }
                }
            }
        }
    }
    
    private fun cancelAuxiliaryRefreshJobs() {
        bannerJob?.cancel()
        bannerJob = null
        topJob?.cancel()
        topJob = null
    }
    
    private fun applyPendingCollectChanges(list: List<ArticleModel>): List<ArticleModel> =
        applyCollectChanges(list, changesDuringLoad)
    
    private fun updateCollection(id: Int, collected: Boolean) {
        if (pageJob != null || topJob?.isActive == true) {
            changesDuringLoad[id] = collected
        }
        _uiState.update { state ->
            val nextTop = updateArticleCollectState(state.topArticles, id, collected)
            val nextArticles = updateArticleCollectState(state.articles, id, collected)
            if (nextTop === state.topArticles && nextArticles === state.articles) {
                state
            } else {
                state.copyWithDisplay(
                    topArticles = nextTop,
                    articles = nextArticles,
                )
            }
        }
    }
    
    private fun onAuthChanged(loggedIn: Boolean) {
        refreshGeneration++
        cancelAuxiliaryRefreshJobs()
        pageJob?.cancel()
        pageJob = null
        isLoadingMoreActive = false
        changesDuringLoad.clear()
        collectRequests.cancelAll()
        // 保留公开列表时沿用下一页，刷新成功后再随列表一起更新。
        val shouldReload = loggedIn || !_uiState.value.hasLoadedOnce
        _uiState.update { state ->
            state.copyWithDisplay(
                topArticles = clearArticleCollectFlags(state.topArticles),
                articles = clearArticleCollectFlags(state.articles),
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
