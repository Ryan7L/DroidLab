package per.goweii.wanandroid.feature.mine.viewmodel

import per.goweii.wanandroid.domain.model.wan.MessageModel
import per.goweii.wanandroid.data.repository.MessageRepository
import kotlinx.coroutines.job
import per.goweii.wanandroid.ui.base.BaseViewModel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import per.goweii.wanandroid.core.auth.AuthState
import per.goweii.wanandroid.core.auth.sessionChanges
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.paging.PageRequestController
import per.goweii.wanandroid.ui.state.PageViewState

data class MessageListUiState(
    val items: List<MessageModel> = emptyList(),
    val totalCount: Int = 0,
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

    private val auth = messageRepository.authState
    private val _uiState = MutableStateFlow(MessageListUiState(hasLoadedOnce = auth.value is AuthState.LoggedOut))
    val uiState: StateFlow<MessageListUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<MessageListUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<MessageListUiEvent> = _uiEvents.receiveAsFlow()

    private val pager = PageRequestController(firstPage = FIRST_PAGE)

    private var requested = false
    private val mutationJobs = SupervisorJob(viewModelScope.coroutineContext.job)

    init {
        launchSafely {
            auth.sessionChanges().collect { loggedIn ->
                pager.cancel(resetCursor = true)
                mutationJobs.cancelChildren()
                _uiState.value = MessageListUiState(hasLoadedOnce = !loggedIn)
                if (loggedIn && requested) retry()
            }
        }
        launchSafely {
            eventBus.events.collect { event ->
                if (event is AppEvent.MessageDeleted) {
                    removeMessageById(event.messageId)
                }
            }
        }
    }

    fun loadInitialIfNeeded() {
        requested = true
        if (!_uiState.value.hasLoadedOnce && !pager.isLoading) {
            retry()
        }
    }

    fun retry() {
        requested = true
        if (auth.value !is AuthState.LoggedIn) return
        launchSafely { refreshForPageRequest() }
    }

    suspend fun refreshForPageRequest(): PageResult = loadPage(append = false)

    suspend fun loadMoreForPageRequest(): PageResult = loadPage(append = true)

    fun deleteMessage(item: MessageModel) {
        if (auth.value !is AuthState.LoggedIn) return
        launchSafely(mutationJobs) {
            when (val result = messageRepository.deleteMessage(item.id)) {
                is AppResult.Success -> removeMessageById(item.id)
                is AppResult.Error -> _uiEvents.trySend(MessageListUiEvent.Error(result.message))
            }
        }
    }

    private fun removeMessageById(messageId: Int) {
        var shouldRefill = false
        _uiState.update { state ->
            val filtered = state.items.filterNot { it.id == messageId }
            if (filtered.size == state.items.size) {
                state
            } else {
                shouldRefill = filtered.isEmpty() && state.hasMore
                state.copy(
                    items = filtered,
                    totalCount = (state.totalCount - 1).coerceAtLeast(filtered.size),
                )
            }
        }
        if (shouldRefill) {
            retry()
        }
    }

    private suspend fun loadPage(append: Boolean): PageResult {
        requested = true
        if (auth.value !is AuthState.LoggedIn) return PageResult.Success(hasMore = false)
        return requestPage(append)
    }

    private suspend fun requestPage(append: Boolean): PageResult = pager.execute(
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
        fetch = { page ->
            if (unreadOnly) {
                messageRepository.getUnreadMessages(page)
            } else {
                messageRepository.getReadMessages(page)
            }
        },
        nextPageOf = { page -> page.curPage + FIRST_PAGE },
        hasMoreOf = { page -> !page.over },
        onSuccess = { page, isAppend ->
            _uiState.update { state ->
                val merged = if (isAppend) {
                    (state.items + page.data).distinctBy { it.id }
                } else {
                    page.data
                }
                state.copy(
                    items = merged,
                    totalCount = page.total.coerceAtLeast(merged.size),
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
            _uiEvents.trySend(MessageListUiEvent.Error(error.message))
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
