package per.goweii.wanandroid.feature.question.viewmodel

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
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.result.AppResult

class QuestionViewModel(private val repository: ArticleRepository) : BaseViewModel() {
    private val _uiState = MutableStateFlow(QuestionUiState())
    val uiState: StateFlow<QuestionUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<QuestionUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<QuestionUiEvent> = _uiEvents.receiveAsFlow()

    private var nextPage: Int = FIRST_PAGE
    private var pageJob: Job? = null
    private var isLoadingMoreActive: Boolean = false
    private val collectJobs = SupervisorJob(viewModelScope.coroutineContext.job)
    private val changesDuringLoad = mutableMapOf<Int, Boolean>()

    init {
        launchSafely {
            AppEventBus.events.collect { event ->
                when (event) {
                    is AppEvent.ArticleCollectChanged -> {
                        val id = event.originId?.takeIf { it > 0 } ?: event.articleId
                        updateCollection(id.toInt(), event.collected)
                    }

                    is AppEvent.AuthStateChanged -> onAuthChanged(event.isLoggedIn)
                    else -> Unit
                }
            }
        }
    }

    fun loadInitialIfNeeded() {
        if (!_uiState.value.hasLoadedOnce && pageJob == null) retry()
    }

    fun retry() {
        launchSafely { refreshForPageRequest() }
    }

    suspend fun refreshForPageRequest(): PageResult = loadPage(append = false)
    suspend fun loadMoreForPageRequest(): PageResult = loadPage(append = true)

    private suspend fun loadPage(append: Boolean): PageResult = coroutineScope {
        val before = _uiState.value
        if (append) {
            if (pageJob != null || !before.hasMore || before.items.isEmpty()) {
                return@coroutineScope PageResult.Cancelled
            }
        } else if (pageJob != null) {
            // 下拉刷新优先：若正在上拉加载更多则主动取消旧分页请求，避免忽略用户刷新意图。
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
        changesDuringLoad.clear()

        if (!append) {
            _uiState.update { state ->
                state.copy(
                    isInitialLoading = state.items.isEmpty(),
                    initialError = null,
                )
            }
        }

        try {
            val result = repository.getWendaList(requestPage)
            ensureActive()
            when (result) {
                is AppResult.Success -> {
                    val page = result.data
                    val pendingChanges = changesDuringLoad.toMap()
                    val received = page.data.map { item ->
                        pendingChanges[item.id]?.let { item.copy(isCollect = it) } ?: item
                    }
                    nextPage = page.curPage + 1
                    _uiState.update { state ->
                        state.copy(
                            hasLoadedOnce = true,
                            isInitialLoading = false,
                            initialError = null,
                            items = if (append) {
                                (state.items + received).distinctBy { it.id }
                            } else {
                                received
                            },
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
                    _uiEvents.trySend(QuestionUiEvent.Error(result.message))
                    PageResult.Failure(result.throwable)
                }
            }
        } finally {
            if (pageJob === currentJob) {
                pageJob = null
                isLoadingMoreActive = false
                changesDuringLoad.clear()
                if (!currentJob.isActive) {
                    _uiState.update { it.copy(isInitialLoading = false) }
                }
            }
        }
    }

    fun toggleCollect(article: ArticleModel, targetCollect: Boolean) {
        val id = article.id
        var accepted = false
        _uiState.update { state ->
            if (id in state.collecting) {
                state
            } else {
                accepted = true
                state.copy(collecting = state.collecting + (id to targetCollect))
            }
        }
        if (!accepted) return

        launchSafely(collectJobs) {
            val result = if (targetCollect) repository.collectArticle(id) else repository.uncollectArticle(id)
            ensureActive()
            _uiState.update { it.copy(collecting = it.collecting - id) }
            when (result) {
                is AppResult.Success -> updateCollection(id, targetCollect)
                is AppResult.Error -> _uiEvents.trySend(QuestionUiEvent.Error(result.message, id))
            }
        }
    }

    private fun updateCollection(id: Int, collected: Boolean) {
        if (pageJob != null) changesDuringLoad[id] = collected
        _uiState.update { state ->
            val index = state.items.indexOfFirst { it.id == id && it.isCollect != collected }
            if (index < 0) {
                state
            } else {
                val updated = state.items.toMutableList()
                updated[index] = state.items[index].copy(isCollect = collected)
                state.copy(items = updated)
            }
        }
    }

    private fun onAuthChanged(loggedIn: Boolean) {
        // 账号切换时取消旧会话中的写入与分页，避免迟到结果污染新会话。
        pageJob?.cancel()
        pageJob = null
        isLoadingMoreActive = false
        collectJobs.cancelChildren()
        // 保留公开列表时沿用下一页，刷新成功后再随列表一起更新。
        val shouldReload = loggedIn || !_uiState.value.hasLoadedOnce
        _uiState.update { state ->
            state.copy(
                items = state.items.map { if (it.isCollect) it.copy(isCollect = false) else it },
                collecting = emptyMap(),
                isInitialLoading = false,
            )
        }
        if (shouldReload) retry()
    }

    private companion object {
        const val FIRST_PAGE = 1
    }
}
