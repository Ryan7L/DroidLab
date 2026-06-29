package com.ryan.wanandroid.module.project.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.module.project.model.ProjectRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class ProjectViewModel: BaseViewModel() {

    private val _projectState = MutableStateFlow<Result<List<ChapterBean>>?>(null)

    val projectState = _projectState.asStateFlow()


    fun getProjectChapters() {
        ProjectRequest.getProjectChapters(rxLife!!,
            object : RequestListener<List<ChapterBean>> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: List<ChapterBean>) {
                   viewModelScope.launch {
                       _projectState.value = Result.success(data)
                   }

                }

                override fun onFailed(code: Int, msg: String?) {
                    viewModelScope.launch {
                        _projectState.value = Result.failure(Exception(msg))
                    }
                }

                override fun onError(handle: ExceptionHandle?) {}

                override fun onFinish() {}
            })
    }
}