package com.ryan.wanandroid.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.utils.listener.SimpleListener
import com.ryan.wanandroid.db.executor.ReadLaterExecutor
import com.ryan.wanandroid.db.model.ReadLaterModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ReadLaterViewModel: BaseViewModel() {

    private val _readLaterListState = MutableStateFlow<Result<List<ReadLaterModel>>?>(null)

    private val _removeReadLaterState = MutableSharedFlow<Result<String>>()

    private val _removeAllReadLaterState = MutableSharedFlow<Result<Unit>>()

    val readLaterListState = _readLaterListState.asStateFlow()

    val removeReadLaterState = _removeReadLaterState.asSharedFlow()

    val removeAllReadLaterState = _removeAllReadLaterState.asSharedFlow()

    private var readLaterExecutor: ReadLaterExecutor? = ReadLaterExecutor()

    override fun onCleared() {
        super.onCleared()
        readLaterExecutor?.destroy()
        readLaterExecutor = null
    }
    fun getList(offset: Int, perPageCount: Int) {
        readLaterExecutor?.getList(offset, perPageCount,
            { data ->
                viewModelScope.launch {
                    _readLaterListState.value = Result.success(data)
                }
            },
            { viewModelScope.launch {
                _readLaterListState.value = Result.failure(Exception("未知错误"))
            } }
        )
    }

    fun remove(link: String) {
        readLaterExecutor?.remove(link,
            object : SimpleListener {
                override fun onResult() {
                    viewModelScope.launch {
                        _removeReadLaterState.emit(Result.success(link))
                    }
                }
            },
            object : SimpleListener {
                override fun onResult() {
                    viewModelScope.launch {
                        _removeReadLaterState.emit(Result.failure(Exception("未知错误")))
                    }
                }
            }
        )
    }

    fun removeAll() {
        readLaterExecutor?.removeAll(
            object : SimpleListener {
                override fun onResult() {
                    viewModelScope.launch {
                        _removeAllReadLaterState.emit(Result.success(Unit))
                    }
                }
            },
            object : SimpleListener {
                override fun onResult() {
                    viewModelScope.launch {
                        _removeAllReadLaterState.emit(Result.failure(Exception("未知错误")))
                    }
                }
            }
        )
    }




}