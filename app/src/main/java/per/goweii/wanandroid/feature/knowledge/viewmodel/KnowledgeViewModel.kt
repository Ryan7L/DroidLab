package per.goweii.wanandroid.feature.knowledge.viewmodel

import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.data.repository.KnowledgeRepository
import per.goweii.wanandroid.core.result.AppResult

/**
 * 知识体系目录页 ViewModel。
 */
class KnowledgeViewModel(
    private val repository: KnowledgeRepository,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(KnowledgeUiState())
    val uiState: StateFlow<KnowledgeUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<KnowledgeUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<KnowledgeUiEvent> = _uiEvents.receiveAsFlow()

    private var loadJob: Job? = null

    fun loadInitialIfNeeded() {
        if (!_uiState.value.hasLoadedOnce && loadJob?.isActive != true) {
            retry()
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
                val result = repository.getSystemTree()
                ensureActive()
                when (result) {
                    is AppResult.Success -> {
                        _uiState.update { state ->
                            state.copy(
                                items = result.data,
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
                        _uiEvents.trySend(KnowledgeUiEvent.Error(result.message))
                    }
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }
}
