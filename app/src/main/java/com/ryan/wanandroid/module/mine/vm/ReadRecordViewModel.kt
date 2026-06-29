package com.ryan.wanandroid.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.db.executor.ReadRecordExecutor
import com.ryan.wanandroid.db.model.ReadRecordModel
import com.ryan.wanandroid.utils.listener.SimpleCallback
import com.ryan.wanandroid.utils.listener.SimpleListener
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ReadRecordViewModel: BaseViewModel() {

    private var readRecordExecutor: ReadRecordExecutor? = ReadRecordExecutor()


    private val _readRecordListState = MutableStateFlow<Result<List<ReadRecordModel>>?>(null)

    private val _removeReadRecordEvent = MutableSharedFlow<Result<String>>()

    private val _removeAllEvent = MutableSharedFlow<Result<Unit>>()

    val readRecordListState = _readRecordListState.asStateFlow()

    val removeReadRecordEvent = _removeReadRecordEvent.asSharedFlow()

    val removeAllEvent = _removeAllEvent.asSharedFlow()

    override fun onCleared() {
        super.onCleared()
        readRecordExecutor?.destroy()
        readRecordExecutor = null
    }

    fun getList(offset: Int, perPageCount: Int) {
        readRecordExecutor?.getList(offset, perPageCount,
            object : SimpleCallback<List<ReadRecordModel>> {
                override fun onResult(data: List<ReadRecordModel>) {
                    viewModelScope.launch {
                        _readRecordListState.value = Result.success(data)
                    }
                }
            },
            object : SimpleListener {
                override fun onResult() {
                    _readRecordListState.value = Result.failure(Exception())
                }
            }
        )
    }

    fun remove(link: String) {
        readRecordExecutor?.remove(link,
            object : SimpleListener {
                override fun onResult() {
                    viewModelScope.launch {
                        _removeReadRecordEvent.emit(Result.success(link))
                    }
                }
            },
            object : SimpleListener {
                override fun onResult() {
                    viewModelScope.launch {
                        _removeReadRecordEvent.emit(Result.failure(Exception()))
                    }
                }
            }
        )
    }

    fun removeAll() {
        readRecordExecutor?.removeAll(
            object : SimpleListener {
                override fun onResult() {
                    viewModelScope.launch {
                        _removeAllEvent.emit(Result.success(Unit))
                    }
                }
            },
            object : SimpleListener {
                override fun onResult() {
                    viewModelScope.launch {
                        _removeAllEvent.emit(Result.failure(Exception()))
                    }
                }
            }
        )
    }


}