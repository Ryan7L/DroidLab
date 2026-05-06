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
            initializer {
                ReadRecordViewModel(ReadingRecordRepo())
            }
        }
        private const val PAGE_SIZE = 20
    }
    
    // region 分页
    
    private val _loadCount = MutableStateFlow(PAGE_SIZE)
    
    /** 下拉刷新：重置为第一页 */
    fun refresh() {
        _loadCount.value = PAGE_SIZE
    }
    
    /** 上拉加载更多：累加一页数量 */
    fun loadMore() {
        _loadCount.value += PAGE_SIZE
    }
    
    // endregion
    
    
    // region 列表状态
    
    private val _readRecordUiState = createUiStateFlow<List<ReadingRecordEntity>?>()
    val readRecordUiState = _readRecordUiState.asStateFlow()
    
    @OptIn(ExperimentalCoroutinesApi::class)
    private val readRecord = _loadCount.flatMapLatest { count ->
        readingRecordRepo.observeReadRecord(0, count).map { _readRecordUiState.emitSuccess(it) }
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
    
    /**
     * 删除单条阅读历史
     *
     * @param link 文章链接（主键）
     */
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
    
    /**
     * 清空所有阅读历史
     *
     * 清空后重置分页，Room 变化自动触发列表刷新
     */
    fun removeAll() {
        viewModelScope.launch {
            runCatching { readingRecordRepo.removeAll() }.onSuccess {
                _loadCount.value = PAGE_SIZE
                _removeAllEvent.emit(Result.success(Unit))
            }.onFailure { _removeAllEvent.emit(Result.failure(it)) }
        }
    }
    
    // endregion
}