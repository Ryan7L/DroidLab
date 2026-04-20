package com.ryan.wanandroid.ui.module.book.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.base.mvvm.vm.emitError
import com.ryan.droidlab.core.base.mvvm.vm.emitSuccessOrEmpty
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.oldModel.model.BookBean
import com.ryan.wanandroid.oldModel.request.BookRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class BookShelfViewModel : BaseViewModel() {
    private val _bookState = createUiStateFlow<List<BookBean>>()//MutableStateFlow<Result<List<BookBean>>?>(null)

    val bookState = _bookState.asStateFlow()
    fun getList() {
        BookRequest.getBookList(rxLife, object : RequestListener<List<BookBean>> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: List<BookBean>) {
                viewModelScope.launch {
                    _bookState.emitSuccessOrEmpty(data,"没有数据"){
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