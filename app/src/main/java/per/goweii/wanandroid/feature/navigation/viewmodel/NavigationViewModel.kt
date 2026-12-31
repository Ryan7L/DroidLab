package per.goweii.wanandroid.feature.navigation.viewmodel

import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.repository.NavigationRepository
import per.goweii.wanandroid.ui.base.BaseViewModel

/**
 * 导航页 ViewModel：负责首次加载、空/错误态重试及四态状态机管理。
 */
class NavigationViewModel(
    private val repository: NavigationRepository,
) : BaseViewModel() {
    
    private val _uiState = MutableStateFlow(NavigationUiState())
    val uiState: StateFlow<NavigationUiState> = _uiState.asStateFlow()
    
    private val _uiEvents = Channel<NavigationUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<NavigationUiEvent> = _uiEvents.receiveAsFlow()
    
    private var loadJob: Job? = null
    
    /** 仅在尚未完成过首次加载且无在途请求时发起加载（视图重建时直接复用已有状态）。 */
    fun loadInitialIfNeeded() {
        if (!_uiState.value.hasLoadedOnce && loadJob?.isActive != true) {
            retry()
        }
    }
    
    /** 手动重试或刷新导航数据（已有在途请求时防重复触发）。 */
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
                val result = repository.getNavigationList()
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
                        _uiEvents.trySend(NavigationUiEvent.Error(result.message))
                    }
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }
}
