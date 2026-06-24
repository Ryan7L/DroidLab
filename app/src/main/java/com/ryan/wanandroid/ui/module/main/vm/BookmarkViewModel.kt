package com.ryan.wanandroid.ui.module.main.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.model.entity.BookmarkEntity
import com.ryan.wanandroid.repository.BookmarkRepo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BookmarkViewModel : BaseViewModel() {

    private val _bookmarkState = MutableStateFlow<Result<List<BookmarkEntity>>?>(null)

    val bookmarkState = _bookmarkState.asStateFlow()

    private val bookmarkRepo = BookmarkRepo()

    fun getList(offset: Int, perPageCount: Int) {
        viewModelScope.launch {
            bookmarkRepo.getPagedBookmarks(offset, perPageCount).onSuccess {
                    _bookmarkState.value = Result.success(it)
                }.onFailure {
                    _bookmarkState.value = Result.failure(Exception())
                }
        }

    }

}