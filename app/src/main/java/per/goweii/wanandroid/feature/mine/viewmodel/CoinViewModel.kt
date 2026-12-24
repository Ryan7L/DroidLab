package per.goweii.wanandroid.feature.mine.viewmodel

import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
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
import per.goweii.wanandroid.data.repository.MineRepository
import per.goweii.wanandroid.domain.model.wan.CoinRecordModel
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.state.PageViewState

/** 我的积分页 UI 状态。 */
data class CoinUiState(
    val totalCoin: Int? = null,
    val items: List<CoinRecordModel> = emptyList(),
    val isInitialLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val initialError: String? = null,
    val hasMore: Boolean = true,
) {
    val viewState: PageViewState
        get() = when {
            items.isNotEmpty() -> PageViewState.CONTENT
            isInitialLoading || !hasLoadedOnce -> PageViewState.LOADING
            initialError != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
}

/** 我的积分页一次性提示事件。 */
sealed interface CoinUiEvent {
    data class Error(val message: String) : CoinUiEvent
}

/**
 * 我的积分页 ViewModel：并发加载个人总积分与 1-based 积分明细分页。
 */
class CoinViewModel(
    private val mineRepository: MineRepository,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(CoinUiState())
    val uiState: StateFlow<CoinUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<CoinUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<CoinUiEvent> = _uiEvents.receiveAsFlow()

    private var nextPage: Int = FIRST_PAGE
    private var pageJob: Job? = null
    private var isLoadingMoreActive: Boolean = false

    fun loadInitialIfNeeded() {
        if (!_uiState.value.hasLoadedOnce && pageJob == null) {
            retry()
        }
    }

    fun retry() {
        launchSafely { refreshForPageRequest() }
    }

    suspend fun refreshForPageRequest(): PageResult = loadPage(append = false)

    suspend fun loadMoreForPageRequest(): PageResult = loadPage(append = true)

    private suspend fun loadPage(append: Boolean): PageResult = coroutineScope {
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

        if (!append) {
            _uiState.update { state ->
                state.copy(
                    isInitialLoading = state.items.isEmpty(),
                    initialError = null,
                )
            }
        }

        try {
            val coinDeferred = if (!append) async { mineRepository.getMyCoinInfo() } else null
            val recordsDeferred = async { mineRepository.getCoinRecords(requestPage) }

            val coinResult = coinDeferred?.await()
            val recordsResult = recordsDeferred.await()
            ensureActive()

            if (coinResult is AppResult.Success) {
                _uiState.update { it.copy(totalCoin = coinResult.data.coinCount) }
            } else if (coinResult is AppResult.Error) {
                _uiEvents.trySend(CoinUiEvent.Error(coinResult.message))
            }

            when (recordsResult) {
                is AppResult.Success -> {
                    val page = recordsResult.data
                    nextPage = page.curPage + FIRST_PAGE
                    _uiState.update { state ->
                        val merged = if (append) {
                            (state.items + page.data).distinctBy { it.id }
                        } else {
                            page.data
                        }
                        state.copy(
                            items = merged,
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
                            initialError = recordsResult.message.takeIf { state.items.isEmpty() },
                        )
                    }
                    _uiEvents.trySend(CoinUiEvent.Error(recordsResult.message))
                    PageResult.Failure(recordsResult.throwable)
                }
            }
        } finally {
            if (pageJob === currentJob) {
                pageJob = null
                isLoadingMoreActive = false
                if (!currentJob.isActive) {
                    _uiState.update { it.copy(isInitialLoading = false) }
                }
            }
        }
    }

    private companion object {
        const val FIRST_PAGE = 1
    }
}
