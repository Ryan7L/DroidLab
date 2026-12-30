package per.goweii.wanandroid.feature.mine.viewmodel

import per.goweii.wanandroid.core.result.AppResult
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
import per.goweii.wanandroid.data.repository.MineRepository
import per.goweii.wanandroid.domain.model.wan.UserCoinModel
import per.goweii.wanandroid.ui.paging.PageRequestController
import per.goweii.wanandroid.ui.state.PageViewState

/** 积分排行榜 UI 状态。 */
data class CoinRankUiState(
    val items: List<UserCoinModel> = emptyList(),
    val isInitialLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val initialError: String? = null,
    val hasMore: Boolean = true,
) {
    val maxCoinCount: Int
        get() = items.firstOrNull()?.coinCount ?: 0

    val viewState: PageViewState
        get() = when {
            items.isNotEmpty() -> PageViewState.CONTENT
            isInitialLoading || !hasLoadedOnce -> PageViewState.LOADING
            initialError != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
}

/** 积分排行榜一次性提示事件。 */
sealed interface CoinRankUiEvent {
    data class Error(val message: String) : CoinRankUiEvent
}

/**
 * 积分排行榜 ViewModel（1-based 分页）。
 */
class CoinRankViewModel(
    private val mineRepository: MineRepository,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(CoinRankUiState())
    val uiState: StateFlow<CoinRankUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<CoinRankUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<CoinRankUiEvent> = _uiEvents.receiveAsFlow()

    private val pager = PageRequestController(firstPage = FIRST_PAGE)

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

    private suspend fun loadPage(append: Boolean): PageResult = pager.execute(
        append = append,
        canAppend = {
            val state = _uiState.value
            state.hasMore && state.items.isNotEmpty()
        },
        onStart = { isAppend ->
            if (!isAppend) {
                _uiState.update { state ->
                    state.copy(
                        isInitialLoading = state.items.isEmpty(),
                        initialError = null,
                    )
                }
            }
        },
        fetch = { page -> mineRepository.getCoinRank(page) },
        nextPageOf = { page -> page.curPage + FIRST_PAGE },
        hasMoreOf = { page -> !page.over },
        onSuccess = { page, isAppend ->
            _uiState.update { state ->
                val merged = if (isAppend) {
                    (state.items + page.data).distinctBy { it.userId }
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
        },
        onError = { error ->
            _uiState.update { state ->
                state.copy(
                    hasLoadedOnce = true,
                    isInitialLoading = false,
                    initialError = error.message.takeIf { state.items.isEmpty() },
                )
            }
            _uiEvents.trySend(CoinRankUiEvent.Error(error.message))
        },
        onFinish = { wasActive ->
            if (!wasActive) {
                _uiState.update { it.copy(isInitialLoading = false) }
            }
        },
    )

    private companion object {
        const val FIRST_PAGE = 1
    }
}
