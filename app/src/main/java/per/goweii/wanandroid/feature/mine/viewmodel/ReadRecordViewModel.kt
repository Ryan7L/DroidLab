package per.goweii.wanandroid.feature.mine.viewmodel

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.data.local.model.ReadRecordModel
import per.goweii.wanandroid.data.repository.ReadRecordRepository
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.ui.state.PageViewState

data class ReadRecordUiState(
    val items: List<ReadRecordModel> = emptyList(),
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

sealed interface ReadRecordUiEvent {
    data object DeleteFailed : ReadRecordUiEvent
}

/**
 * 阅读历史列表 ViewModel：直接响应式订阅 Room [ReadRecordRepository.observeAll]，自动实时反映阅读进度与标题变更。
 */
class ReadRecordViewModel(
    private val readRecordRepository: ReadRecordRepository,
) : BaseViewModel() {
    
    private val _uiState = MutableStateFlow(ReadRecordUiState())
    val uiState: StateFlow<ReadRecordUiState> = _uiState.asStateFlow()
    
    private val _uiEvents = Channel<ReadRecordUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<ReadRecordUiEvent> = _uiEvents.receiveAsFlow()
    
    init {
        observeRecords()
    }
    
    fun retry() {
        _uiState.update { it.copy(error = null) }
        observeRecords()
    }
    
    fun remove(link: String) {
        launchSafely(onError = { _uiEvents.trySend(ReadRecordUiEvent.DeleteFailed) }) {
            readRecordRepository.remove(link)
        }
    }
    
    fun removeAll() {
        launchSafely(onError = { _uiEvents.trySend(ReadRecordUiEvent.DeleteFailed) }) {
            readRecordRepository.removeAll()
        }
    }
    
    private fun observeRecords() {
        launchSafely {
            readRecordRepository.observeAll()
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            hasLoadedOnce = true,
                            error = e.message ?: "读取失败",
                        )
                    }
                }
                .collect { list ->
                    _uiState.value = ReadRecordUiState(
                        items = list,
                        hasLoadedOnce = true,
                        error = null,
                    )
                }
        }
    }
}
