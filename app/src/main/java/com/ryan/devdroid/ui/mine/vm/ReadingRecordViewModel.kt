package com.ryan.devdroid.ui.mine.vm


import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.data.repository.ReadingRecordRepository
import com.ryan.devdroid.domain.model.ReadingRecordModel
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 阅读记录列表页的完整 UI 状态，设计上与 BookmarkListUiState 保持一致的结构，
 * 但 refresh 的语义不同：见 ReadingRecordViewModel.refresh() 的说明。
 */
data class ReadingRecordListUiState(
    val data: List<ReadingRecordModel> = emptyList(),
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val lastAction: LastAction? = null
) {
    sealed interface LastAction {
        data class RefreshResult(val success: Boolean) : LastAction
        data class LoadMoreResult(val success: Boolean, val hasMore: Boolean) : LastAction
        data object DeleteFailure : LastAction
        data object AllCleared : LastAction
    }
}

class ReadingRecordViewModel(
    private val repo: ReadingRecordRepository
) : BaseViewModel() {
    
    private val _uiState = MutableStateFlow(ReadingRecordListUiState())
    val uiState = _uiState.asStateFlow()
    
    /**
     * 刷新：与 BookmarkViewModel.refresh() 的"增量追加到头部"模型不同，
     * 这里必须整体替换（重新拉取第一页），不能做增量合并。
     *
     * 原因：阅读记录里，已存在的记录会因为用户重新打开文章而被"touch"
     * （更新 lastTime，可能还更新 title/percent），排序键 lastTime 变化后，
     * 这条记录会从列表中原来的位置"跳"到最前面——它不是一条新记录，
     * 只是位置变了。如果沿用"只拉比游标更新的记录追加到头部"这种增量模型，
     * 会导致这条被 touch 的记录同时出现在头部（新查到的）和原位置（旧列表里还留着），
     * 造成重复项。整体替换从根源上避免了这个问题，因为每次都是最新真实状态的完整快照，
     * 不需要在客户端做任何合并/去重推断。
     *
     * 这也是为什么 ReadingRecordRepository 没有提供类似 getNewerThan 的增量查询方法——
     * 这个数据模型本身就不支持"增量刷新"这个概念，只有"整页重新拉取"是正确的。
     */
    fun refresh() {
        if (_uiState.value.isRefreshing) return
        
        if (_uiState.value.isLoadingMore) {
            _uiState.update {
                it.copy(lastAction = ReadingRecordListUiState.LastAction.RefreshResult(success = true))
            }
            return
        }
        
        _uiState.update { it.copy(isRefreshing = true) }
        
        viewModelScope.launch {
            val result = repo.getReadingRecordPage(offset = 0, count = PER_PAGE_COUNT)
            
            result.onSuccess { newData ->
                _uiState.update { state ->
                    state.copy(
                        data = newData,
                        isRefreshing = false,
                        lastAction = ReadingRecordListUiState.LastAction.RefreshResult(success = true)
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        lastAction = ReadingRecordListUiState.LastAction.RefreshResult(success = false)
                    )
                }
            }
        }
    }
    
    /**
     * 上拉加载更多：游标用当前 data.size 现算，逻辑和 BookmarkViewModel 完全一致，
     * 因为"向后翻页"这件事不受"已存在记录会被 touch 重排"这个特性影响——
     * 翻页翻到的是"当前从未加载过的、更靠后的记录"，这部分不会因为排序变化而受影响
     * （排序变化只会把记录"往前挪"，不会让新出现在尾部翻页范围内的记录产生歧义）。
     */
    fun loadMore() {
        if (_uiState.value.isLoadingMore) return
        
        _uiState.update { it.copy(isLoadingMore = true) }
        
        viewModelScope.launch {
            val offset = _uiState.value.data.size
            val result = repo.getReadingRecordPage(offset, PER_PAGE_COUNT)
            
            result.onSuccess { newData ->
                val hasMore = newData.size >= PER_PAGE_COUNT
                _uiState.update { state ->
                    state.copy(
                        data = state.data + newData,
                        isLoadingMore = false,
                        lastAction = ReadingRecordListUiState.LastAction.LoadMoreResult(
                            success = true, hasMore = hasMore
                        )
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        lastAction = ReadingRecordListUiState.LastAction.LoadMoreResult(
                            success = false, hasMore = true
                        )
                    )
                }
            }
        }
    }
    
    /** 删除单条阅读记录 */
    fun remove(url: String) {
        viewModelScope.launch {
            val result = repo.remove(url)
            
            result.onSuccess {
                _uiState.update { state ->
                    state.copy(data = state.data.filterNot { it.url == url })
                }
            }.onFailure {
                _uiState.update {
                    it.copy(lastAction = ReadingRecordListUiState.LastAction.DeleteFailure)
                }
            }
        }
    }
    
    /** 清空全部阅读记录 */
    fun removeAll() {
        viewModelScope.launch {
            val result = repo.removeAll()
            
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        data = emptyList(),
                        lastAction = ReadingRecordListUiState.LastAction.AllCleared
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(lastAction = ReadingRecordListUiState.LastAction.DeleteFailure)
                }
            }
        }
    }
    
    /**
     * 供 Activity 在收到 EventBus 通知（其他页面新增/更新了阅读记录）时调用。
     * 直接复用 refresh() 的整体替换逻辑即可保证数据正确——
     * 不需要为"新增"和"更新"两种通知分别处理，因为无论哪种情况，
     * 重新拉取第一页都能拿到最新的真实状态。
     */
    fun onExternalDataChanged() {
        refresh()
    }
    
    fun consumeLastAction() {
        _uiState.update { it.copy(lastAction = null) }
    }
    
    private companion object {
        const val PER_PAGE_COUNT = 20
    }
}