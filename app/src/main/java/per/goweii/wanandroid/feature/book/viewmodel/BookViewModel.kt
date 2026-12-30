package per.goweii.wanandroid.feature.book.viewmodel

import per.goweii.wanandroid.data.repository.TutorialRepository
import kotlinx.coroutines.Job
import per.goweii.wanandroid.ui.base.BaseViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.core.result.AppResult

/**
 * 教程列表页（首页二楼书架）ViewModel：复用 [TutorialRepository] 拉取官方教程清单、阅读进度与状态筛选。
 */
class BookViewModel(
    private val repository: TutorialRepository,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(BookUiState())
    val uiState: StateFlow<BookUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<BookUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<BookUiEvent> = _uiEvents.receiveAsFlow()

    private var loadJob: Job? = null

    fun loadInitialIfNeeded() {
        refreshProgress()
        if (!_uiState.value.hasLoadedOnce && loadJob?.isActive != true) {
            retry()
        }
    }

    fun selectFilter(filter: BookShelfFilter) {
        _uiState.update { state ->
            if (state.filter == filter) state else state.copy(filter = filter)
        }
    }

    /** 刷新本地已记录的各教程最近阅读进度，用于在二楼书架卡片同步展示。 */
    fun refreshProgress() {
        val progressMap = runCatching { repository.getAllProgress() }.getOrDefault(emptyMap())
        _uiState.update { state ->
            if (state.progressByBookId == progressMap) state else state.copy(progressByBookId = progressMap)
        }
    }

    fun retry() {
        if (loadJob?.isActive == true) return
        loadJob = launchSafely {
            _uiState.update { state ->
                state.copy(
                    isLoading = state.items.isEmpty(),
                    errorMessage = null,
                )
            }
            try {
                val result = repository.getTutorials()
                ensureActive()
                when (result) {
                    is AppResult.Success -> {
                        val progressMap = runCatching { repository.getAllProgress() }.getOrDefault(emptyMap())
                        _uiState.update { state ->
                            state.copy(
                                items = result.data,
                                progressByBookId = progressMap,
                                isLoading = false,
                                hasLoadedOnce = true,
                                errorMessage = null,
                            )
                        }
                    }

                    is AppResult.Error -> {
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                hasLoadedOnce = true,
                                errorMessage = result.message.takeIf { state.items.isEmpty() },
                            )
                        }
                        _uiEvents.trySend(BookUiEvent.Error(result.message))
                    }
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }
}
