package per.goweii.wanandroid.feature.mine.viewmodel

import per.goweii.wanandroid.core.result.AppResult
import kotlinx.coroutines.job
import per.goweii.wanandroid.ui.base.BaseViewModel
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import per.goweii.wanandroid.core.auth.AuthState
import per.goweii.wanandroid.core.auth.sessionChanges
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.data.repository.MineRepository
import per.goweii.wanandroid.domain.model.wan.CoinRecordModel
import per.goweii.wanandroid.domain.model.wan.UserCoinModel
import per.goweii.wanandroid.ui.state.PageViewState

/** 积分与排行页签。 */
enum class CoinTab {
    RANK,
    RECORD,
}

/** 我的积分与排行页统一 UI 状态。 */
data class CoinUiState(
    val activeTab: CoinTab = CoinTab.RANK,
    val myCoinInfo: UserCoinModel? = null,
    val heroStats: CoinHeroStats? = null,
    // 排行榜状态
    val rankItems: List<UserCoinModel> = emptyList(),
    val isRankInitialLoading: Boolean = false,
    val hasRankLoadedOnce: Boolean = false,
    val rankInitialError: String? = null,
    val hasMoreRank: Boolean = true,
    // 积分明细状态
    val recordItems: List<CoinRecordModel> = emptyList(),
    val isRecordInitialLoading: Boolean = false,
    val hasRecordLoadedOnce: Boolean = false,
    val recordInitialError: String? = null,
    val hasMoreRecord: Boolean = true,
) {
    val activeViewState: PageViewState
        get() = when (activeTab) {
            CoinTab.RANK -> when {
                rankItems.isNotEmpty() -> PageViewState.CONTENT
                isRankInitialLoading || !hasRankLoadedOnce -> PageViewState.LOADING
                rankInitialError != null -> PageViewState.ERROR
                else -> PageViewState.EMPTY
            }

            CoinTab.RECORD -> when {
                recordItems.isNotEmpty() -> PageViewState.CONTENT
                isRecordInitialLoading || !hasRecordLoadedOnce -> PageViewState.LOADING
                recordInitialError != null -> PageViewState.ERROR
                else -> PageViewState.EMPTY
            }
        }

    val activeHasItems: Boolean
        get() = when (activeTab) {
            CoinTab.RANK -> rankItems.isNotEmpty()
            CoinTab.RECORD -> recordItems.isNotEmpty()
        }

    val activeHasMore: Boolean
        get() = when (activeTab) {
            CoinTab.RANK -> hasMoreRank
            CoinTab.RECORD -> hasMoreRecord
        }
}

/** 积分与排行页一次性提示事件。 */
sealed interface CoinUiEvent {
    data class Error(val message: String) : CoinUiEvent
}

/**
 * 我的积分与排行统一 ViewModel：
 * 并发拉取个人积分、积分明细（同时驱动「今日获得」与「连续签到」统计）与全站排行榜分页。
 */
class CoinViewModel(
    private val mineRepository: MineRepository,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(CoinUiState())
    val uiState: StateFlow<CoinUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<CoinUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<CoinUiEvent> = _uiEvents.receiveAsFlow()

    private var nextRankPage: Int = FIRST_PAGE
    private var nextRecordPage: Int = FIRST_PAGE
    private var rankJob: Job? = null
    private var recordJob: Job? = null
    private var isRankLoadingMore: Boolean = false
    private var isRecordLoadingMore: Boolean = false
    private var initialStarted: Boolean = false
    private var summaryJob: Job? = null

    private fun isLoggedIn() = mineRepository.authState.value is AuthState.LoggedIn

    init {
        launchSafely {
            mineRepository.authState.sessionChanges().collect { loggedIn ->
                rankJob?.cancel()
                recordJob?.cancel()
                summaryJob?.cancel()
                rankJob = null
                recordJob = null
                summaryJob = null
                isRankLoadingMore = false
                isRecordLoadingMore = false
                nextRankPage = FIRST_PAGE
                nextRecordPage = FIRST_PAGE
                val tab = _uiState.value.activeTab
                _uiState.value = CoinUiState(activeTab = tab, hasRecordLoadedOnce = !loggedIn)
                if (initialStarted) {
                    initialStarted = false
                    loadInitialIfNeeded(tab)
                }
            }
        }
    }

    fun selectTab(tab: CoinTab) {
        if (_uiState.value.activeTab == tab) return
        _uiState.update { it.copy(activeTab = tab) }
        when (tab) {
            CoinTab.RANK -> if (!_uiState.value.hasRankLoadedOnce && rankJob == null) {
                launchSafely { loadRankPage(append = false) }
            }

            CoinTab.RECORD -> if (!_uiState.value.hasRecordLoadedOnce && recordJob == null) {
                launchSafely { loadRecordPage(append = false, withMyCoin = _uiState.value.myCoinInfo == null) }
            }
        }
    }

    fun loadInitialIfNeeded(initialTab: CoinTab = CoinTab.RANK) {
        if (initialStarted) return
        initialStarted = true
        _uiState.update { it.copy(activeTab = initialTab, hasRecordLoadedOnce = !isLoggedIn()) }
        launchSafely {
            coroutineScope {
                val rankDeferred = async { loadRankPage(append = false) }
                val recordDeferred = if (isLoggedIn()) {
                    async { loadRecordPage(append = false, withMyCoin = true) }
                } else {
                    null
                }
                rankDeferred.await()
                recordDeferred?.await()
            }
        }
    }

    fun retryActive() {
        launchSafely { refreshForPageRequest() }
    }

    suspend fun refreshForPageRequest(): PageResult = when (_uiState.value.activeTab) {
        CoinTab.RANK -> coroutineScope {
            val myCoinDeferred = if (isLoggedIn()) {
                async { refreshMyCoinAndTodayStats() }
            } else {
                null
            }
            val result = loadRankPage(append = false)
            myCoinDeferred?.await()
            result
        }

        CoinTab.RECORD -> loadRecordPage(append = false, withMyCoin = true)
    }

    suspend fun loadMoreForPageRequest(): PageResult = when (_uiState.value.activeTab) {
        CoinTab.RANK -> loadRankPage(append = true)
        CoinTab.RECORD -> loadRecordPage(append = true, withMyCoin = false)
    }

    private suspend fun refreshMyCoinAndTodayStats() = coroutineScope {
        if (summaryJob != null) return@coroutineScope
        val current = coroutineContext.job
        summaryJob = current
        try {
            val coinResult = mineRepository.getMyCoinInfo()
            ensureActive()
            if (coinResult is AppResult.Success) updateMyCoinInfo(coinResult.data)
        } finally {
            if (summaryJob === current) summaryJob = null
        }
    }

    private suspend fun loadRankPage(append: Boolean): PageResult = coroutineScope {
        val before = _uiState.value
        if (append) {
            if (rankJob != null || !before.hasMoreRank || before.rankItems.isEmpty()) {
                return@coroutineScope PageResult.Cancelled
            }
        } else if (rankJob != null) {
            if (isRankLoadingMore) {
                rankJob?.cancel()
                rankJob = null
                isRankLoadingMore = false
            } else {
                return@coroutineScope PageResult.Cancelled
            }
        }

        val currentJob = coroutineContext.job
        val requestPage = if (append) nextRankPage else FIRST_PAGE
        rankJob = currentJob
        isRankLoadingMore = append

        if (!append) {
            _uiState.update { state ->
                state.copy(
                    isRankInitialLoading = state.rankItems.isEmpty(),
                    rankInitialError = null,
                )
            }
        }

        try {
            val result = mineRepository.getCoinRank(requestPage)
            ensureActive()
            when (result) {
                is AppResult.Success -> {
                    val page = result.data
                    nextRankPage = page.curPage + FIRST_PAGE
                    _uiState.update { state ->
                        val merged = if (append) {
                            (state.rankItems + page.data).distinctBy { it.userId }
                        } else {
                            page.data
                        }
                        state.copy(
                            rankItems = merged,
                            hasRankLoadedOnce = true,
                            isRankInitialLoading = false,
                            rankInitialError = null,
                            hasMoreRank = !page.over,
                        )
                    }
                    PageResult.Success(hasMore = !page.over)
                }

                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            hasRankLoadedOnce = true,
                            isRankInitialLoading = false,
                            rankInitialError = result.message.takeIf { state.rankItems.isEmpty() },
                        )
                    }
                    if (_uiState.value.activeTab == CoinTab.RANK) {
                        _uiEvents.trySend(CoinUiEvent.Error(result.message))
                    }
                    PageResult.Failure(result.throwable)
                }
            }
        } finally {
            if (rankJob === currentJob) {
                rankJob = null
                isRankLoadingMore = false
                if (!currentJob.isActive) {
                    _uiState.update { it.copy(isRankInitialLoading = false) }
                }
            }
        }
    }

    private suspend fun loadRecordPage(append: Boolean, withMyCoin: Boolean): PageResult = coroutineScope {
        if (!isLoggedIn()) {
            _uiState.update {
                it.copy(
                    hasRecordLoadedOnce = true,
                    isRecordInitialLoading = false,
                    recordItems = emptyList(),
                    hasMoreRecord = false,
                )
            }
            return@coroutineScope PageResult.Success(hasMore = false)
        }
        val before = _uiState.value
        if (append) {
            if (recordJob != null || !before.hasMoreRecord || before.recordItems.isEmpty()) {
                return@coroutineScope PageResult.Cancelled
            }
        } else if (recordJob != null) {
            if (isRecordLoadingMore) {
                recordJob?.cancel()
                recordJob = null
                isRecordLoadingMore = false
            } else {
                return@coroutineScope PageResult.Cancelled
            }
        }

        val currentJob = coroutineContext.job
        val requestPage = if (append) nextRecordPage else FIRST_PAGE
        recordJob = currentJob
        isRecordLoadingMore = append

        if (!append) {
            _uiState.update { state ->
                state.copy(
                    isRecordInitialLoading = state.recordItems.isEmpty(),
                    recordInitialError = null,
                )
            }
        }

        try {
            val coinDeferred = if (withMyCoin) async { mineRepository.getMyCoinInfo() } else null
            val recordsDeferred = async { mineRepository.getCoinRecords(requestPage) }

            val coinResult = coinDeferred?.await()
            val recordsResult = recordsDeferred.await()
            ensureActive()

            if (coinResult is AppResult.Success) {
                updateMyCoinInfo(coinResult.data)
            } else if (coinResult is AppResult.Error && _uiState.value.activeTab == CoinTab.RECORD) {
                _uiEvents.trySend(CoinUiEvent.Error(coinResult.message))
            }

            when (recordsResult) {
                is AppResult.Success -> {
                    val page = recordsResult.data
                    nextRecordPage = page.curPage + FIRST_PAGE
                    _uiState.update { state ->
                        val merged = if (append) {
                            (state.recordItems + page.data).distinctBy { it.id }
                        } else {
                            page.data
                        }
                        val recalculatedStats = state.myCoinInfo?.let { info ->
                            CoinStatsCalculator.calculate(info, merged)
                        }
                        state.copy(
                            recordItems = merged,
                            heroStats = recalculatedStats ?: state.heroStats,
                            hasRecordLoadedOnce = true,
                            isRecordInitialLoading = false,
                            recordInitialError = null,
                            hasMoreRecord = !page.over,
                        )
                    }
                    PageResult.Success(hasMore = !page.over)
                }

                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            hasRecordLoadedOnce = true,
                            isRecordInitialLoading = false,
                            recordInitialError = recordsResult.message.takeIf { state.recordItems.isEmpty() },
                        )
                    }
                    if (_uiState.value.activeTab == CoinTab.RECORD) {
                        _uiEvents.trySend(CoinUiEvent.Error(recordsResult.message))
                    }
                    PageResult.Failure(recordsResult.throwable)
                }
            }
        } finally {
            if (recordJob === currentJob) {
                recordJob = null
                isRecordLoadingMore = false
                if (!currentJob.isActive) {
                    _uiState.update { it.copy(isRecordInitialLoading = false) }
                }
            }
        }
    }

    private fun updateMyCoinInfo(info: UserCoinModel) {
        _uiState.update { state ->
            state.copy(
                myCoinInfo = info,
                heroStats = CoinStatsCalculator.calculate(info, state.recordItems),
            )
        }
    }

    private companion object {
        const val FIRST_PAGE = 1
    }
}
