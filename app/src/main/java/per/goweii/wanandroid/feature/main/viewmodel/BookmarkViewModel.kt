package per.goweii.wanandroid.feature.main.viewmodel

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.data.repository.ReadLaterRepository
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.data.local.model.ReadLaterModel

data class BookmarkUiState(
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

/**
 * 书签（稍后阅读）Fragment ViewModel：直接响应式订阅 Room [ReadLaterRepository.observeAll]。
 */
class BookmarkViewModel(
    private val readLaterRepository: ReadLaterRepository,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(BookmarkUiState())
    val uiState: StateFlow<BookmarkUiState> = _uiState.asStateFlow()

    init {
        observeBookmarks()
    }

    fun retry() {
        _uiState.update { it.copy(error = null) }
        observeBookmarks()
    }

    private fun observeBookmarks() {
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
                    _uiState.value = BookmarkUiState(
                        items = list,
                        hasLoadedOnce = true,
                        error = null,
                    )
                }
        }
    }
}
