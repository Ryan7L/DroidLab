package per.goweii.wanandroid.feature.mine.viewmodel

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.data.local.model.ReadLaterModel
import per.goweii.wanandroid.data.repository.ReadLaterRepository
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.ui.state.PageViewState

data class ReadLaterUiState(
    val items: List<ReadLaterModel> = emptyList(),
    val hasLoadedOnce: Boolean = false,
    val error: String? = null,
) {
    val viewState: PageViewState
        get() = when {
            items.isNotEmpty() -> PageViewState.CONTENT
            !hasLoadedOnce -> PageViewState.LOADING
            error != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
}

sealed interface ReadLaterUiEvent {
    data object DeleteFailed : ReadLaterUiEvent
}

/**
 * 稍后阅读列表 ViewModel：直接响应式订阅 Room [ReadLaterRepository.observeAll]，彻底替代旧分页/EventBus 同步。
 */
class ReadLaterViewModel(
    private val readLaterRepository: ReadLaterRepository,
) : BaseViewModel() {
    
    private val _uiState = MutableStateFlow(ReadLaterUiState())
    val uiState: StateFlow<ReadLaterUiState> = _uiState.asStateFlow()
    
    private val _uiEvents = Channel<ReadLaterUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<ReadLaterUiEvent> = _uiEvents.receiveAsFlow()
    
    init {
        observeRecords()
    }
    
    fun retry() {
        _uiState.update { it.copy(error = null) }
        observeRecords()
    }
    
    fun remove(link: String) {
        launchSafely(onError = { _uiEvents.trySend(ReadLaterUiEvent.DeleteFailed) }) {
            readLaterRepository.remove(link)
        }
    }
    
    fun removeAll() {
        launchSafely(onError = { _uiEvents.trySend(ReadLaterUiEvent.DeleteFailed) }) {
            readLaterRepository.removeAll()
        }
    }
    
    private fun observeRecords() {
        launchSafely {
            readLaterRepository.observeAll()
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            hasLoadedOnce = true,
                            error = e.message ?: "读取失败",
                        )
                    }
                }
                .collect { list ->
                    _uiState.value = ReadLaterUiState(
                        items = list,
                        hasLoadedOnce = true,
                        error = null,
                    )
                }
        }
    }
}
