package com.ryan.wanandroid.ui.module.book.vm

import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.base.mvvm.vm.emitError
import com.ryan.droidlab.core.base.mvvm.vm.emitSuccess
import com.ryan.droidlab.core.base.mvvm.vm.requestAsState
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.BookDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.BookModel
import com.ryan.wanandroid.http.request.BookRequest
import com.ryan.wanandroid.repository.WanRepo
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class BookShelfViewModel(private val wanRepo: WanRepo) : BaseViewModel() {
    companion object{
        val Factory = viewModelFactory {
            initializer {
                BookShelfViewModel(WanRepo())
            }
        }
    }
    private val _bookState = createUiStateFlow<List<BookModel>?>()

    val bookState = _bookState.asStateFlow()
    fun getList() {
        requestAsState(_bookState, transformer = {
            it.takeIf { list->!list.isNullOrEmpty() }
        }){
            wanRepo.getBooks()
        }
//        BookRequest.getBookList(rxLife, object : RequestListener<List<BookDto>> {
//            override fun onStart() {
//            }
//
//            override fun onSuccess(code: Int, data: List<BookDto>) {
//                viewModelScope.launch {
//                    _bookState.emitSuccess(data.map { it.toModel() })
//
//                }
//            }
//
//            override fun onFailed(code: Int, msg: String?) {
//                viewModelScope.launch {
//                    _bookState.emitError(msg,code)
//                }
//            }
//
//            override fun onError(handle: ExceptionHandle?) {
//            }
//
//            override fun onFinish() {
//            }
//        })
    }
}