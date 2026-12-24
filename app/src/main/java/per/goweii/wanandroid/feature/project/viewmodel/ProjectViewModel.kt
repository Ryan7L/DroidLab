package per.goweii.wanandroid.feature.project.viewmodel

import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.data.repository.ProjectRepository
import per.goweii.wanandroid.core.result.AppResult

/**
 * 项目容器页 ViewModel：管理项目分类列表与子 Tab 置顶信号（替代旧 `ScrollTopEvent`）。
 */
class ProjectViewModel(
    private val repository: ProjectRepository,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(ProjectUiState())
    val uiState: StateFlow<ProjectUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<ProjectUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<ProjectUiEvent> = _uiEvents.receiveAsFlow()

    private val _scrollTopEvents = MutableSharedFlow<Int>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val scrollTopEvents: SharedFlow<Int> = _scrollTopEvents.asSharedFlow()

    private var loadJob: Job? = null

    fun loadInitialIfNeeded() {
        if (!_uiState.value.hasLoadedOnce && loadJob?.isActive != true) {
            loadChapters()
        }
    }

    fun loadChapters() {
        if (loadJob?.isActive == true) return
        loadJob = launchSafely {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val result = repository.getProjectTree()
                ensureActive()
                when (result) {
                    is AppResult.Success -> {
                        _uiState.update {
                            it.copy(
                                chapters = result.data,
                                isLoading = false,
                                hasLoadedOnce = true,
                            )
                        }
                    }

                    is AppResult.Error -> {
                        _uiState.update { it.copy(isLoading = false) }
                        _uiEvents.trySend(ProjectUiEvent.Error(result.message))
                    }
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun requestScrollTop(position: Int) {
        if (position >= 0) {
            _scrollTopEvents.tryEmit(position)
        }
    }
}
