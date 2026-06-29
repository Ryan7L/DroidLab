package com.ryan.wanandroid.module.main.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.db.executor.ReadLaterExecutor
import com.ryan.wanandroid.db.model.ReadLaterModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BookmarkViewModel: BaseViewModel() {

    private val _bookmarkState = MutableStateFlow<Result<List<ReadLaterModel>>?>(null)

    val bookmarkState = _bookmarkState.asStateFlow()

    private var mReadLaterExecutor: ReadLaterExecutor = ReadLaterExecutor()

    override fun onCleared() {
        super.onCleared()
        mReadLaterExecutor.destroy()
    }
    fun getList(offset: Int, perPageCount: Int) {
        mReadLaterExecutor.getList(offset, perPageCount, {
            viewModelScope.launch {
                _bookmarkState.value = Result.success(it)
            }
        }, {
            viewModelScope.launch {
                _bookmarkState.value = Result.failure(Exception())
            }
        })
    }

}