package per.goweii.wanandroid.feature.explore.viewmodel

import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.repository.ExploreRepository
import kotlinx.coroutines.job
import per.goweii.wanandroid.ui.base.BaseViewModel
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
import per.goweii.wanandroid.core.config.DailyNewsPlatform

/**
 * 发现页（今日热榜）ViewModel：
 * - 支持多选已订阅平台持久化（勾选几个顶部即展示几个 Tab）与当前活跃平台切换；
 * - 切换平台时自动取消旧平台在途请求并递增请求令牌，彻底杜绝快速切换平台导致的数据错位。
 */
class ExploreViewModel(
    private val repository: ExploreRepository,
    initialPlatform: DailyNewsPlatform = DailyNewsPlatform.JUEJIN,
    initialEnabledPlatforms: List<DailyNewsPlatform> = DailyNewsPlatform.entries,
    private val onPlatformChanged: (DailyNewsPlatform) -> Unit = {},
    private val onEnabledPlatformsChanged: (List<DailyNewsPlatform>) -> Unit = {},
) : BaseViewModel() {

    private val normalizedInitialEnabled = DailyNewsPlatform.normalizeSelection(initialEnabledPlatforms)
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

    private var requestToken: Long = 0L
    private var activeJob: Job? = null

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
            executeLoad(token = token, targetPlatform = targetPlatform)
        }
        if (job.isActive) {
            activeJob = job
        }
    }

    /** 切换当前活跃热点平台：持久化选中项、取消旧平台请求并立即触发新平台加载。 */
    fun selectPlatform(platform: DailyNewsPlatform) {
        if (platform == _uiState.value.platform) return
        onPlatformChanged(platform)
        activeJob?.cancel()
        activeJob = null
        val token = ++requestToken
        _uiState.update { state ->
            ExploreUiState(
                platform = platform,
                enabledPlatforms = state.enabledPlatforms,
                items = emptyList(),
                isInitialLoading = true,
                hasLoadedOnce = false,
                initialError = null,
            )
        }
        val job = launchSafely {
            executeLoad(token = token, targetPlatform = platform)
        }
        if (job.isActive) {
            activeJob = job
        }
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
        (val platform, val enabledPlatforms) = _uiState.value
        val activeStillEnabled = platform in normalized
        if (normalized == enabledPlatforms && activeStillEnabled) return

        onEnabledPlatformsChanged(normalized)
        if (activeStillEnabled) {
            _uiState.update { it.copy(enabledPlatforms = normalized) }
            return
        }

        val nextActive = normalized.first()
        onPlatformChanged(nextActive)
        activeJob?.cancel()
        activeJob = null
        val token = ++requestToken
        _uiState.update {
            ExploreUiState(
                platform = nextActive,
                enabledPlatforms = normalized,
                items = emptyList(),
                isInitialLoading = true,
                hasLoadedOnce = false,
                initialError = null,
            )
        }
        val job = launchSafely {
            executeLoad(token = token, targetPlatform = nextActive)
        }
        if (job.isActive) {
            activeJob = job
        }
    }

    /** 供 `SmartRefreshLayout.bindPageRequests` 调用的下拉刷新挂起入口。 */
    suspend fun refreshForPageRequest(): PageResult {
        if (activeJob?.isActive == true) {
            return PageResult.Cancelled
        }
        val token = ++requestToken
        val targetPlatform = _uiState.value.platform
        return executeLoad(token = token, targetPlatform = targetPlatform)
    }

    private suspend fun executeLoad(
        token: Long,
        targetPlatform: DailyNewsPlatform,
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
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            items = result.data,
                            isInitialLoading = false,
                            hasLoadedOnce = true,
                            initialError = null,
                        )
                    }
                    PageResult.Success(hasMore = false)
                }

                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            isInitialLoading = false,
                            hasLoadedOnce = true,
                            initialError = result.message.takeIf { state.items.isEmpty() },
                        )
                    }
                    _uiEvents.trySend(ExploreUiEvent.Error(result.message))
                    PageResult.Failure(result.throwable)
                }
            }
        } finally {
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
}
