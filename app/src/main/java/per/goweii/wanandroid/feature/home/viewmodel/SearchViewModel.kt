package per.goweii.wanandroid.feature.home.viewmodel

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.data.repository.SearchRepository
import per.goweii.wanandroid.domain.model.wan.HotKeyModel
import per.goweii.wanandroid.core.result.AppResult

/** 搜索宿主与历史/热词页统一状态。 */
data class SearchUiState(
    val hotKeys: List<HotKeyModel> = emptyList(),
    val history: List<String> = emptyList(),
    val isRemoveMode: Boolean = false,
    val isShowingResult: Boolean = false,
    val activeQuery: String = "",
)

/** 搜索宿主与结果页之间的单向指令流。 */
sealed interface SearchCommand {
    data class ExecuteSearch(val keyword: String) : SearchCommand
    data object ClearResult : SearchCommand
}

/**
 * 搜索容器共享 ViewModel：
 * - 统一管理热词加载、本地搜索历史增删清、编辑删除模式与历史/结果页切换；
 * - 取代旧版 `SearchActivity ↔ SearchHistoryFragment ↔ SearchResultFragment` 双向强引用调用。
 */
class SearchViewModel(
    private val searchRepository: SearchRepository,
    private val maxHistoryCountProvider: () -> Int = { DEFAULT_MAX_HISTORY },
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState(history = searchRepository.getHistory()))
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val _commands = MutableSharedFlow<SearchCommand>(extraBufferCapacity = 16)
    val commands: SharedFlow<SearchCommand> = _commands.asSharedFlow()

    private var hotKeyJob: Job? = null
    private var hotKeysLoaded: Boolean = false

    fun loadHotKeysIfNeeded() {
        if (hotKeysLoaded || hotKeyJob?.isActive == true) return
        hotKeyJob = launchSafely {
            when (val result = searchRepository.getHotKeys()) {
                is AppResult.Success -> {
                    hotKeysLoaded = true
                    _uiState.update { it.copy(hotKeys = result.data) }
                }

                is AppResult.Error -> Unit
            }
        }
    }

    /** 提交搜索：空关键词切回历史页并清空结果；非空关键词记录历史并通知结果页发起搜索。 */
    fun submitSearch(rawKeyword: String) {
        val keyword = rawKeyword.trim()
        if (keyword.isEmpty()) {
            clearQuery()
            return
        }
        val maxCount = maxHistoryCountProvider().coerceAtLeast(1)
        val updatedHistory = buildList {
            add(keyword)
            _uiState.value.history.forEach { existing ->
                if (existing != keyword && size < maxCount) {
                    add(existing)
                }
            }
        }
        searchRepository.saveHistory(updatedHistory)
        _uiState.update {
            it.copy(
                history = updatedHistory,
                isRemoveMode = false,
                isShowingResult = true,
                activeQuery = keyword,
            )
        }
        _commands.tryEmit(SearchCommand.ExecuteSearch(keyword))
    }

    /** 仅切回搜索历史页（如点击返回键），保留输入框内容。 */
    fun showHistory() {
        _uiState.update { it.copy(isShowingResult = false) }
    }

    /** 清空输入框时切回历史页并清空结果列表。 */
    fun clearQuery() {
        _uiState.update { it.copy(isShowingResult = false, activeQuery = "") }
        _commands.tryEmit(SearchCommand.ClearResult)
    }

    fun setRemoveMode(enabled: Boolean) {
        _uiState.update { state ->
            val target = enabled && state.history.isNotEmpty()
            if (state.isRemoveMode == target) state else state.copy(isRemoveMode = target)
        }
    }

    fun toggleRemoveMode() {
        setRemoveMode(!_uiState.value.isRemoveMode)
    }

    fun removeHistoryItem(keyword: String) {
        val updated = _uiState.value.history.filterNot { it == keyword }
        searchRepository.saveHistory(updated)
        _uiState.update { state ->
            state.copy(
                history = updated,
                isRemoveMode = state.isRemoveMode && updated.isNotEmpty(),
            )
        }
    }

    fun clearAllHistory() {
        searchRepository.saveHistory(emptyList())
        _uiState.update { it.copy(history = emptyList(), isRemoveMode = false) }
    }

    private companion object {
        const val DEFAULT_MAX_HISTORY = 20
    }
}
