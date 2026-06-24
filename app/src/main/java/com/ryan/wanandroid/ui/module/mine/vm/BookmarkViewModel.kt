package com.ryan.wanandroid.ui.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.model.entity.BookmarkEntity
import com.ryan.wanandroid.repository.BookmarkRepo
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BookmarkViewModel : BaseViewModel() {

    private val _readLaterListState = MutableStateFlow<Result<List<BookmarkEntity>>?>(null)

    private val _removeReadLaterState = MutableSharedFlow<Result<String>>()

    private val _removeAllReadLaterState = MutableSharedFlow<Result<Unit>>()

    val readLaterListState = _readLaterListState.asStateFlow()

    val removeReadLaterState = _removeReadLaterState.asSharedFlow()

    val removeAllReadLaterState = _removeAllReadLaterState.asSharedFlow()


    private val bookmarkRepo = BookmarkRepo()

    fun getList(offset: Int, perPageCount: Int) {
        viewModelScope.launch {
            bookmarkRepo.getPagedBookmarks(offset, perPageCount).onSuccess {
                _readLaterListState.value = Result.success(it)
            }.onFailure {
                _readLaterListState.value = Result.failure(Exception("未知错误"))
            }
        }

    }

    fun remove(link: String) {
        viewModelScope.launch {
            bookmarkRepo.removeBookmark(link).onSuccess {
                _removeReadLaterState.emit(Result.success(link))
            }.onFailure {
                _removeReadLaterState.emit(Result.failure(Exception("未知错误")))
            }
        }
    }

    fun removeAll() {
        viewModelScope.launch {
            bookmarkRepo.removeAllBookmarks().onSuccess {
                _removeAllReadLaterState.emit(Result.success(Unit))
            }.onFailure {
                _removeAllReadLaterState.emit(Result.failure(Exception("未知错误")))
            }
        }
    }


}