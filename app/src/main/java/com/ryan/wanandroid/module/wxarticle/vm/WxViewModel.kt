package com.ryan.wanandroid.module.wxarticle.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.module.wxarticle.model.WxRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class WxViewModel: BaseViewModel() {

    private val _articleState = MutableStateFlow<Result<List<ChapterBean>>?>(null)

    val articleState = _articleState.asStateFlow()

    fun getWxArticleChapters() {
        WxRequest.getWxArticleChapters(rxLife!!, object : RequestListener<List<ChapterBean>> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: List<ChapterBean>) {
                viewModelScope.launch {
                    _articleState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String?) {
                viewModelScope.launch {
                    _articleState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle?) {

            }

            override fun onFinish() {

            }
        })
    }


}