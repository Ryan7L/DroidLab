package per.goweii.wanandroid.feature.mine.viewmodel

import androidx.lifecycle.viewModelScope
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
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
import per.goweii.wanandroid.core.auth.AuthState
import per.goweii.wanandroid.core.auth.sessionChanges
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.repository.CollectionRepository
import per.goweii.wanandroid.domain.model.wan.CollectWebsiteModel
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.ui.state.PageViewState

/** 我的收藏-网址 Tab UI 状态。 */
data class CollectionLinkUiState(
    val items: List<CollectWebsiteModel> = emptyList(),
    val isInitialLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val initialError: String? = null,
) {
    val viewState: PageViewState
        get() = when {
            items.isNotEmpty() -> PageViewState.CONTENT
            isInitialLoading || !hasLoadedOnce -> PageViewState.LOADING
            initialError != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
}

/** 我的收藏-网址 Tab 一次性提示事件。 */
sealed interface CollectionLinkUiEvent {
    data class Error(val message: String) : CollectionLinkUiEvent
}

/**
 * 我的收藏网址列表 ViewModel：负责全量加载、下拉刷新、编辑与删除网址及 `AppEventBus` 跨页同步。
 */
class CollectionLinkViewModel(
    private val collectionRepository: CollectionRepository,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : BaseViewModel() {
    
    private val auth = collectionRepository.authState
    private val _uiState =
        MutableStateFlow(CollectionLinkUiState(hasLoadedOnce = auth.value is AuthState.LoggedOut))
    val uiState: StateFlow<CollectionLinkUiState> = _uiState.asStateFlow()
    
    private val _uiEvents = Channel<CollectionLinkUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<CollectionLinkUiEvent> = _uiEvents.receiveAsFlow()
    
    private var loadJob: Job? = null
    
    private var requested = false
    private val mutationJobs = SupervisorJob(viewModelScope.coroutineContext.job)
    
    init {
        launchSafely {
            auth.sessionChanges().collect { loggedIn ->
                loadJob?.cancel()
                loadJob = null
                mutationJobs.cancelChildren()
                _uiState.value = CollectionLinkUiState(hasLoadedOnce = !loggedIn)
                if (loggedIn && requested) retry()
            }
        }
        launchSafely {
            eventBus.events.collect { event ->
                if (event is AppEvent.WebsiteCollectChanged) {
                    if (event.collected) {
                        if (_uiState.value.hasLoadedOnce) {
                            retry()
                        }
                    } else {
                        _uiState.update { state ->
                            val filtered = state.items.filterNot { it.id == event.collectId }
                            if (filtered.size == state.items.size) state else state.copy(items = filtered)
                        }
                    }
                }
            }
        }
    }
    
    fun loadInitialIfNeeded() {
        requested = true
        if (!_uiState.value.hasLoadedOnce && loadJob == null) {
            retry()
        }
    }
    
    fun retry() {
        requested = true
        if (auth.value !is AuthState.LoggedIn) return
        launchSafely { refreshForPageRequest() }
    }
    
    suspend fun refreshForPageRequest(): PageResult = coroutineScope {
        requested = true
        if (auth.value !is AuthState.LoggedIn) return@coroutineScope PageResult.Success(hasMore = false)
        if (loadJob != null) {
            return@coroutineScope PageResult.Cancelled
        }
        val currentJob = coroutineContext.job
        loadJob = currentJob
        _uiState.update { state ->
            state.copy(
                isInitialLoading = state.items.isEmpty(),
                initialError = null,
            )
        }
        try {
            val result = collectionRepository.getCollectWebsites()
            ensureActive()
            when (result) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            items = result.data,
                            hasLoadedOnce = true,
                            isInitialLoading = false,
                            initialError = null,
                        )
                    }
                    PageResult.Success(hasMore = false)
                }
                
                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            hasLoadedOnce = true,
                            isInitialLoading = false,
                            initialError = result.message.takeIf { state.items.isEmpty() },
                        )
                    }
                    _uiEvents.trySend(CollectionLinkUiEvent.Error(result.message))
                    PageResult.Failure(result.throwable)
                }
            }
        } finally {
            if (loadJob === currentJob) {
                loadJob = null
                if (!currentJob.isActive) {
                    _uiState.update { it.copy(isInitialLoading = false) }
                }
            }
        }
    }
    
    fun updateWebsite(id: Int, name: String, link: String) {
        if (auth.value !is AuthState.LoggedIn) return
        launchSafely(mutationJobs) {
            when (val result =
                collectionRepository.updateCollectWebsite(id = id, name = name, link = link)) {
                is AppResult.Success -> {
                    val updatedItem = result.data
                    _uiState.update { state ->
                        state.copy(
                            items = state.items.map { if (it.id == updatedItem.id) updatedItem else it },
                        )
                    }
                }
                
                is AppResult.Error -> {
                    _uiEvents.trySend(CollectionLinkUiEvent.Error(result.message))
                }
            }
        }
    }
    
    fun deleteWebsite(id: Int) {
        if (auth.value !is AuthState.LoggedIn) return
        launchSafely(mutationJobs) {
            when (val result = collectionRepository.deleteCollectWebsite(id = id)) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        state.copy(items = state.items.filterNot { it.id == id })
                    }
                }
                
                is AppResult.Error -> {
                    _uiEvents.trySend(CollectionLinkUiEvent.Error(result.message))
                }
            }
        }
    }
}
