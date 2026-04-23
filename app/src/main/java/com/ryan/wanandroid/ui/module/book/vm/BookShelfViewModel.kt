package com.ryan.wanandroid.ui.module.book.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.base.mvvm.vm.emitError
import com.ryan.droidlab.core.base.mvvm.vm.emitSuccessOrEmpty
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.BookDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.BookModel
import com.ryan.wanandroid.http.request.BookRequest
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class BookShelfViewModel : BaseViewModel() {
    private val _bookState = createUiStateFlow<List<BookModel>>()//MutableStateFlow<Result<List<BookBean>>?>(null)

    val bookState = _bookState.asStateFlow()
    fun getList() {
        BookRequest.getBookList(rxLife, object : RequestListener<List<BookDto>> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: List<BookDto>) {
                viewModelScope.launch {
                    _bookState.emitSuccessOrEmpty(data.map { it.toModel() },"没有数据"){
                        data.isEmpty()
                    }
                }
            }

            override fun onFailed(code: Int, msg: String?) {
                viewModelScope.launch {
                    _bookState.emitError(msg,code)
                }
            }

            override fun onError(handle: ExceptionHandle?) {
            }

            override fun onFinish() {
            }
        })
    }
}