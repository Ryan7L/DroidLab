package com.ryan.wanandroid.module.main.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.ArticleShareEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.MainRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class ShareArticleViewModel: BaseViewModel() {


    private val _event = MutableSharedFlow<Result<Unit>>()

    val event = _event.asSharedFlow()

    fun shareArticle(title: String, link: String) {
        addToRxLife(MainRequest.shareArticle(title, link, object : RequestListener<BaseBean> {
            override fun onStart() {
                showLoadingDialog()
            }

            override fun onSuccess(code: Int, data: BaseBean?) {
                ArticleShareEvent().post()
               viewModelScope.launch {
                   _event.emit(Result.success(Unit))
               }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _event.emit(Result.failure(Exception(msg)))
                }
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {
                dismissLoadingDialog()
            }
        }))
    }

}