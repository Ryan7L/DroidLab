package com.ryan.wanandroid.ui.module.mine.vm

import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.common.base.mvvm.vm.emitError
import com.ryan.wanandroid.common.base.mvvm.vm.emitLoading
import com.ryan.wanandroid.common.base.mvvm.vm.emitSuccess
import com.ryan.wanandroid.common.base.mvvm.vm.sendFailure
import com.ryan.wanandroid.common.base.mvvm.vm.sendSuccess
import com.ryan.wanandroid.model.entity.ReadingRecordEntity
import com.ryan.wanandroid.repository.ReadingRecordRepo
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class ReadingRecordViewModel(private val readingRecordRepo: ReadingRecordRepo) : BaseViewModel() {
    companion object {
        val Factory = viewModelFactory {
            initializer {
                ReadingRecordViewModel(ReadingRecordRepo())
            }
        }
        const val PAGE_SIZE = 20
    }
    
    private var offset = 0
    var isRefreshing = true
        private set
    
    private val _readingRecordUiState = createUiStateFlow<List<ReadingRecordEntity>>()
    
    val readingRecordUiState = _readingRecordUiState.asStateFlow()
    
    private val _removeEvent = createEventChannel<String?>()
    
    val removeEvent = _removeEvent.receiveAsFlow()
    
    fun refresh() {
        isRefreshing = true
        viewModelScope.launch {
            runCatching {
                //此状态其实是没用到的，但是为了避免StateFlow不会发射相同值的问题，修改一下_readingRecordUiState的值，让他前后不会相同
                //为什么会出现这个问题，当现在已经是最新数据时，再此刷新就会出现刷新前后数据一致
                _readingRecordUiState.emitLoading()
                readingRecordRepo.getReadRecord(0, PAGE_SIZE)
            }.onSuccess {
                offset = it.size
                _readingRecordUiState.emitSuccess(it)
            }.onFailure {
                _readingRecordUiState.emitError(it.message)
            }
        }
    }
    
    fun loadMore() {
        isRefreshing = false
        viewModelScope.launch {
            runCatching {
                _readingRecordUiState.emitLoading()
                readingRecordRepo.getReadRecord(offset, PAGE_SIZE + 1)
            }.onSuccess { list ->
                isOver = list.size <= PAGE_SIZE          // 没有多余的那条 = 到底了
                val displayList = list.take(PAGE_SIZE)   // 只展示 PAGE_SIZE 条
                offset += displayList.size
                _readingRecordUiState.emitSuccess(displayList)
            }.onFailure {
                _readingRecordUiState.emitError(it.message)
            }
        }
    }
    var isOver: Boolean = false
        private set
    
    fun remove(link: String?) {
        val removeAll = link.isNullOrBlank()
        viewModelScope.launch {
            runCatching {
                if (removeAll) {
                    readingRecordRepo.removeAll()
                } else {
                    readingRecordRepo.remove(link)
                }
            }.onSuccess {
                offset = if (removeAll) {
                    0
                } else {
                    (offset - 1).coerceAtLeast(0)
                }
                _removeEvent.sendSuccess(link)
            }.onFailure {
                _removeEvent.sendFailure()
            }
        }
    }
}