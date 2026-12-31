package per.goweii.wanandroid.feature.explore.viewmodel

import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import per.goweii.wanandroid.core.config.DailyNewsPlatform
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.repository.ExploreRepository
import per.goweii.wanandroid.domain.model.trending.DailyNewsModel
import per.goweii.wanandroid.ui.base.BaseViewModel

/**
 * 发现页（今日热榜）ViewModel：
 * - 支持多选已订阅平台持久化（勾选几个顶部即展示几个 Tab）与当前活跃平台切换；
 * - 切换平台时自动取消旧平台在途请求并递增请求令牌，彻底杜绝快速切换平台导致的数据错位；
 * - 内置按平台 3 分钟内存缓存（下拉刷新强制绕过）+ 180ms 延迟 Loading 防闪烁，避免来回切平台或快响应时闪白。
 */
class ExploreViewModel(
    private val repository: ExploreRepository,
    initialPlatform: DailyNewsPlatform = DailyNewsPlatform.JUEJIN,
    initialEnabledPlatforms: List<DailyNewsPlatform> = DailyNewsPlatform.entries,
    private val onPlatformChanged: (DailyNewsPlatform) -> Unit = {},
    private val onEnabledPlatformsChanged: (List<DailyNewsPlatform>) -> Unit = {},
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS,
    private val loadingDelayMs: Long = DEFAULT_LOADING_DELAY_MS,
) : BaseViewModel() {
    
    private data class CachedPlatformNews(
        val items: List<DailyNewsModel>,
        val cachedAtMs: Long,
    )
    
    private val normalizedInitialEnabled =
        DailyNewsPlatform.normalizeSelection(initialEnabledPlatforms)
    private val normalizedInitialPlatform = if (initialPlatform in normalizedInitialEnabled) {
        initialPlatform
    } else {
        normalizedInitialEnabled.first()
    }
    
    private val _uiState = MutableStateFlow(
        ExploreUiState(
            platform = normalizedInitialPlatform,
            enabledPlatforms = normalizedInitialEnabled,
        ),
    )
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()
    
    private val _uiEvents = Channel<ExploreUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<ExploreUiEvent> = _uiEvents.receiveAsFlow()
    
    private val platformCache = LinkedHashMap<DailyNewsPlatform, CachedPlatformNews>()
    private var requestToken: Long = 0L
    private var activeJob: Job? = null
    private var delayedLoadingJob: Job? = null
    
    /** 仅在尚未完成过首次加载且无在途请求时发起加载（视图重建或 Tab 切回时复用已有状态）。 */
    fun loadInitialIfNeeded() {
        if (!_uiState.value.hasLoadedOnce && activeJob?.isActive != true) {
            retry()
        }
    }
    
    /** 空态/错误态手动重试（已有在途请求时防重复触发）。 */
    fun retry() {
        if (activeJob?.isActive == true) return
        val token = ++requestToken
        val targetPlatform = _uiState.value.platform
        val job = launchSafely {
            executeLoad(
                token = token,
                targetPlatform = targetPlatform,
                preserveContentOnError = false
            )
        }
        if (job.isActive) {
            activeJob = job
        }
    }
    
    /** 切换当前活跃热点平台：持久化选中项、优先命中 3 分钟内存缓存，未命中时取消旧请求并防闪加载。 */
    fun selectPlatform(platform: DailyNewsPlatform) {
        if (platform == _uiState.value.platform) return
        switchToPlatform(platform = platform, enabledPlatforms = _uiState.value.enabledPlatforms)
    }
    
    /**
     * 更新多选订阅平台集合：
     * - 空列表直接忽略（至少保留一个平台）；
     * - 当前活跃平台仍在勾选列表内时仅更新顶部 Tab 列表，不重复刷新当前榜单；
     * - 若当前活跃平台被取消勾选，自动切换至新列表首个平台并触发加载。
     */
    fun updateEnabledPlatforms(selected: Collection<DailyNewsPlatform>) {
        if (selected.isEmpty()) return
        val normalized = DailyNewsPlatform.normalizeSelection(selected)
        val current = _uiState.value
        val activeStillEnabled = current.platform in normalized
        if (normalized == current.enabledPlatforms && activeStillEnabled) return
        
        onEnabledPlatformsChanged(normalized)
        if (activeStillEnabled) {
            _uiState.update { it.copy(enabledPlatforms = normalized) }
            return
        }
        
        switchToPlatform(platform = normalized.first(), enabledPlatforms = normalized)
    }
    
    /** 供 `SmartRefreshLayout.bindPageRequests` 调用的下拉刷新挂起入口（始终绕过内存缓存）。 */
    suspend fun refreshForPageRequest(): PageResult {
        if (activeJob?.isActive == true) {
            return PageResult.Cancelled
        }
        val token = ++requestToken
        val targetPlatform = _uiState.value.platform
        return executeLoad(
            token = token,
            targetPlatform = targetPlatform,
            preserveContentOnError = _uiState.value.itemsPlatform == targetPlatform && _uiState.value.items.isNotEmpty(),
        )
    }
    
    private fun switchToPlatform(
        platform: DailyNewsPlatform,
        enabledPlatforms: List<DailyNewsPlatform>,
    ) {
        onPlatformChanged(platform)
        activeJob?.cancel()
        activeJob = null
        delayedLoadingJob?.cancel()
        delayedLoadingJob = null
        val token = ++requestToken
        
        val cached = getFreshCache(platform)
        if (cached != null) {
            _uiState.update {
                ExploreUiState(
                    platform = platform,
                    itemsPlatform = platform,
                    enabledPlatforms = enabledPlatforms,
                    items = cached.items,
                    isInitialLoading = false,
                    hasLoadedOnce = true,
                    initialError = null,
                )
            }
            return
        }
        
        val hadVisibleItems = _uiState.value.items.isNotEmpty()
        if (hadVisibleItems && loadingDelayMs > 0L) {
            // 暂留旧列表直至超过 loadingDelayMs，避免快响应下「旧列表闪白 → Loading 闪一帧 → 新列表闪出」
            _uiState.update { state ->
                state.copy(
                    platform = platform,
                    enabledPlatforms = enabledPlatforms,
                    isInitialLoading = false,
                    initialError = null,
                )
            }
            delayedLoadingJob = launchSafely {
                delay(loadingDelayMs)
                if (token == requestToken && _uiState.value.platform == platform && _uiState.value.itemsPlatform != platform) {
                    _uiState.update { state ->
                        state.copy(
                            items = emptyList(),
                            itemsPlatform = null,
                            isInitialLoading = true,
                            hasLoadedOnce = false,
                            initialError = null,
                        )
                    }
                }
            }
        } else {
            _uiState.update {
                ExploreUiState(
                    platform = platform,
                    itemsPlatform = null,
                    enabledPlatforms = enabledPlatforms,
                    items = emptyList(),
                    isInitialLoading = true,
                    hasLoadedOnce = false,
                    initialError = null,
                )
            }
        }
        
        val job = launchSafely {
            executeLoad(token = token, targetPlatform = platform, preserveContentOnError = false)
        }
        if (job.isActive) {
            activeJob = job
        }
    }
    
    private fun getFreshCache(platform: DailyNewsPlatform): CachedPlatformNews? {
        if (cacheTtlMs <= 0L) return null
        val entry = platformCache[platform] ?: return null
        val ageMs = clockMs() - entry.cachedAtMs
        if (ageMs !in 0..cacheTtlMs) {
            platformCache.remove(platform)
            return null
        }
        return entry
    }
    
    private suspend fun executeLoad(
        token: Long,
        targetPlatform: DailyNewsPlatform,
        preserveContentOnError: Boolean,
    ): PageResult = coroutineScope {
        val currentJob = coroutineContext.job
        val previousJob = activeJob
        if (previousJob == null || !previousJob.isActive) {
            activeJob = currentJob
        }
        
        _uiState.update { state ->
            if (token != requestToken || state.platform != targetPlatform) {
                state
            } else {
                state.copy(
                    isInitialLoading = state.items.isEmpty(),
                    initialError = null,
                )
            }
        }
        
        try {
            val result = repository.getDailyNews(targetPlatform.platformCode)
            ensureActive()
            if (token != requestToken || _uiState.value.platform != targetPlatform) {
                return@coroutineScope PageResult.Cancelled
            }
            delayedLoadingJob?.cancel()
            delayedLoadingJob = null
            when (result) {
                is AppResult.Success -> {
                    platformCache[targetPlatform] = CachedPlatformNews(
                        items = result.data,
                        cachedAtMs = clockMs(),
                    )
                    _uiState.update { state ->
                        state.copy(
                            items = result.data,
                            itemsPlatform = targetPlatform,
                            isInitialLoading = false,
                            hasLoadedOnce = true,
                            initialError = null,
                        )
                    }
                    PageResult.Success(hasMore = false)
                }
                
                is AppResult.Error -> {
                    _uiState.update { state ->
                        if (preserveContentOnError && state.items.isNotEmpty() && state.itemsPlatform == targetPlatform) {
                            state.copy(
                                isInitialLoading = false,
                                hasLoadedOnce = true,
                                initialError = null,
                            )
                        } else {
                            state.copy(
                                items = emptyList(),
                                itemsPlatform = null,
                                isInitialLoading = false,
                                hasLoadedOnce = true,
                                initialError = result.message,
                            )
                        }
                    }
                    _uiEvents.trySend(ExploreUiEvent.Error(result.message))
                    PageResult.Failure(result.throwable)
                }
            }
        } finally {
            if (token == requestToken) {
                delayedLoadingJob?.cancel()
                delayedLoadingJob = null
            }
            if (activeJob === currentJob || activeJob?.isActive != true) {
                if (token == requestToken) {
                    activeJob = null
                    if (!currentJob.isActive) {
                        _uiState.update { it.copy(isInitialLoading = false) }
                    }
                }
            }
        }
    }
    
    companion object {
        const val DEFAULT_CACHE_TTL_MS: Long = 3L * 60L * 1000L
        const val DEFAULT_LOADING_DELAY_MS: Long = 180L
    }
}
