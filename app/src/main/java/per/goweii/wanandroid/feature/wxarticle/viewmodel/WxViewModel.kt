package per.goweii.wanandroid.feature.wxarticle.viewmodel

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
import per.goweii.wanandroid.data.repository.WxArticleRepository
import per.goweii.wanandroid.core.result.AppResult

/**
 * 公众号容器页 ViewModel：管理公众号分类列表与子 Tab 置顶信号（替代旧 `ScrollTopEvent`）。
 */
class WxViewModel(
    private val repository: WxArticleRepository,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(WxUiState())
    val uiState: StateFlow<WxUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<WxUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<WxUiEvent> = _uiEvents.receiveAsFlow()

    private val _scrollTopEvents = MutableSharedFlow<Int>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val scrollTopEvents: SharedFlow<Int> = _scrollTopEvents.asSharedFlow()

    private var loadJob: Job? = null

    /** 仅在尚未成功加载且无在途请求时拉取公众号列表。 */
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
                val result = repository.getWxArticleChapters()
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
                        _uiEvents.trySend(WxUiEvent.Error(result.message))
                    }
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    /** 通知指定下标的公众号子页平滑滚动至顶部。 */
    fun requestScrollTop(position: Int) {
        if (position >= 0) {
            _scrollTopEvents.tryEmit(position)
        }
    }
}
