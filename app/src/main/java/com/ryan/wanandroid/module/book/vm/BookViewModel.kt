package com.ryan.wanandroid.module.book.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.book.model.BookBean
import com.ryan.wanandroid.module.book.model.BookRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class BookViewModel : BaseViewModel() {
    private val _bookState = MutableStateFlow<Result<List<BookBean>>?>(null)

    val bookState = _bookState.asStateFlow()
    fun getList() {
        BookRequest.getBookList(rxLife, object : RequestListener<List<BookBean>> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: List<BookBean>) {
                viewModelScope.launch {
                    _bookState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String?) {
                viewModelScope.launch {
                    _bookState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle?) {
            }

            override fun onFinish() {
            }
        })
    }
}