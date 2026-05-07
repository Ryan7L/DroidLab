package com.ryan.wanandroid.ui.module.mine.vm

import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.base.mvvm.vm.emitError
import com.ryan.droidlab.core.base.mvvm.vm.emitSuccess
import com.ryan.wanandroid.model.entity.ReadingRecordEntity
import com.ryan.wanandroid.repository.ReadingRecordRepo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReadRecordViewModel(
    private val readingRecordRepo: ReadingRecordRepo
) : BaseViewModel() {
    
    companion object {
        val Factory = viewModelFactory {
            initializer { ReadRecordViewModel(ReadingRecordRepo()) }
        }
        private const val PAGE_SIZE = 20
    }
    
    // region 分页
    
    /**
     * count  : 本次请求的总条数
     * version: 值变化时强制触发 flatMapLatest 重新订阅（用于相同 count 下的重试）
     */
    private data class PageRequest(val count: Int, val version: Int = 0)
    
    private val _pageRequest = MutableStateFlow(PageRequest(PAGE_SIZE))
    
    val currentLoadCount get() = _pageRequest.value.count
    
    var isRefreshing = true
        private set
    
    /** 下拉刷新：重置为第一页，版本号自增保证一定触发 */
    fun refresh() {
        isRefreshing = true
        val current = _pageRequest.value
        _pageRequest.value = if (current.count == PAGE_SIZE) {
            // count 不变，靠 version 强制触发
            current.copy(version = current.version + 1)
        } else {
            PageRequest(PAGE_SIZE)
        }
    }
    
    /** 上拉加载更多：累加一页 */
    fun loadMore() {
        isRefreshing = false
        _pageRequest.value = _pageRequest.value.let {
            it.copy(count = it.count + PAGE_SIZE)
        }
    }
    
    /** 重试加载更多：count 不变，version 自增强制重新请求 */
    fun retryLoadMore() {
        isRefreshing = false
        _pageRequest.value = _pageRequest.value.copy(
            version = _pageRequest.value.version + 1
        )
    }
    
    // endregion
    
    
    // region 列表状态
    
    private val _readRecordUiState = createUiStateFlow<List<ReadingRecordEntity>>()
    val readRecordUiState = _readRecordUiState.asStateFlow()
    
    @OptIn(ExperimentalCoroutinesApi::class)
    private val readRecord = _pageRequest.flatMapLatest { req ->
        readingRecordRepo.observeReadRecord(0, req.count).map { _readRecordUiState.emitSuccess(it) }
            .catch { _readRecordUiState.emitError() }
    }.stateIn(
        scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = null
    )
    
    // endregion
    
    
    // region 删除事件
    
    private val _removeEvent = MutableSharedFlow<Result<String>>()
    val removeEvent = _removeEvent.asSharedFlow()
    
    private val _removeAllEvent = MutableSharedFlow<Result<Unit>>()
    val removeAllEvent = _removeAllEvent.asSharedFlow()
    
    fun remove(link: String) {
        viewModelScope.launch {
            runCatching { readingRecordRepo.remove(link) }.onSuccess {
                    _removeEvent.emit(
                        Result.success(
                            link
                        )
                    )
                }.onFailure { _removeEvent.emit(Result.failure(it)) }
        }
    }
    
    fun removeAll() {
        viewModelScope.launch {
            runCatching { readingRecordRepo.removeAll() }.onSuccess {
                    isRefreshing = true
                    // 清空后重置，version 自增保证触发
                    _pageRequest.value = PageRequest(PAGE_SIZE)
                    _removeAllEvent.emit(Result.success(Unit))
                }.onFailure { _removeAllEvent.emit(Result.failure(it)) }
        }
    }
    
    // endregion
}