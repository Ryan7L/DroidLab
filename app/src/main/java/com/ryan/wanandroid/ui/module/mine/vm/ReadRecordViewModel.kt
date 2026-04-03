package com.ryan.wanandroid.ui.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.model.entity.ReadHistoryEntity
import com.ryan.wanandroid.repository.ReadHistoryRepo
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ReadRecordViewModel : BaseViewModel() {


    private val readHistoryRepo = ReadHistoryRepo()


    private val _readRecordListState = MutableStateFlow<Result<List<ReadHistoryEntity>>?>(null)

    private val _removeReadRecordEvent = MutableSharedFlow<Result<String>>()

    private val _removeAllEvent = MutableSharedFlow<Result<Unit>>()

    val readRecordListState = _readRecordListState.asStateFlow()

    val removeReadRecordEvent = _removeReadRecordEvent.asSharedFlow()

    val removeAllEvent = _removeAllEvent.asSharedFlow()


    fun getList(offset: Int, perPageCount: Int) {
        viewModelScope.launch {
            readHistoryRepo.getPagedHistory(offset, perPageCount).onSuccess {
                _readRecordListState.value = Result.success(it)
            }.onFailure {
                _readRecordListState.value = Result.failure(Exception())
            }
        }
    }

    fun remove(link: String) {
        viewModelScope.launch {
            readHistoryRepo.removeHistory(link).onSuccess {
                    _removeReadRecordEvent.emit(Result.success(link))
                }.onFailure {
                    _removeReadRecordEvent.emit(Result.failure(Exception()))
                }
        }
    }

    fun removeAll() {
        viewModelScope.launch {
            readHistoryRepo.removeAllHistory().onSuccess {
                _removeAllEvent.emit(Result.success(Unit))
            }.onFailure {
                _removeAllEvent.emit(Result.failure(Exception()))
            }
        }
    }


}