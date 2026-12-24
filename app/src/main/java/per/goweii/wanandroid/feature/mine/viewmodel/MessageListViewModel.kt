package per.goweii.wanandroid.feature.mine.viewmodel

import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Job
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
import per.goweii.wanandroid.data.repository.MessageRepository
import per.goweii.wanandroid.domain.model.wan.MessageModel
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.state.PageViewState

data class MessageListUiState(
    val items: List<MessageModel> = emptyList(),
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

sealed interface MessageListUiEvent {
    data class Error(val message: String) : MessageListUiEvent
}

/**
 * 站内消息列表共享 ViewModel（通过 [unreadOnly] 区分未读/已读 1-based 分页与删除同步）。
 */
class MessageListViewModel(
    private val unreadOnly: Boolean,
    private val messageRepository: MessageRepository,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(MessageListUiState())
    val uiState: StateFlow<MessageListUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<MessageListUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<MessageListUiEvent> = _uiEvents.receiveAsFlow()

    private var nextPage: Int = FIRST_PAGE
    private var pageJob: Job? = null
    private var isLoadingMoreActive: Boolean = false

    init {
        launchSafely {
            eventBus.events.collect { event ->
                if (event is AppEvent.MessageDeleted) {
                    val beforeSize = _uiState.value.items.size
                    val filtered = _uiState.value.items.filterNot { it.id == event.messageId }
                    if (filtered.size != beforeSize) {
                        _uiState.update { it.copy(items = filtered) }
                        if (filtered.isEmpty() && _uiState.value.hasMore) {
                            retry()
                        }
                    }
                }
            }
        }
    }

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

    fun deleteMessage(item: MessageModel) {
        launchSafely {
            when (val result = messageRepository.deleteMessage(item.id)) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        state.copy(items = state.items.filterNot { it.id == item.id })
                    }
                }

                is AppResult.Error -> {
                    _uiEvents.trySend(MessageListUiEvent.Error(result.message))
                }
            }
        }
    }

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
            val result = if (unreadOnly) {
                messageRepository.getUnreadMessages(requestPage)
            } else {
                messageRepository.getReadMessages(requestPage)
            }
            ensureActive()
            when (result) {
                is AppResult.Success -> {
                    val page = result.data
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
                            initialError = result.message.takeIf { state.items.isEmpty() },
                        )
                    }
                    _uiEvents.trySend(MessageListUiEvent.Error(result.message))
                    PageResult.Failure(result.throwable)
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
