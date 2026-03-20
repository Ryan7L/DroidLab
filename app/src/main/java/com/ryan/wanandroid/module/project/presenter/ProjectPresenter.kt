package com.ryan.wanandroid.module.project.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.module.project.model.ProjectRequest
import com.ryan.wanandroid.module.project.view.ProjectView
import per.goweii.rxhttp.request.exception.ExceptionHandle

class ProjectPresenter : BasePresenter<ProjectView>() {

    fun getProjectChapters() {
        ProjectRequest.getProjectChapters(rxLife,
            object : RequestListener<List<ChapterBean>> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: List<ChapterBean>) {
                    if (isAttach) {
                        baseView?.getProjectChaptersSuccess(code, data)
                    }
                }

                override fun onFailed(code: Int, msg: String?) {
                    if (isAttach) {
                        baseView?.getProjectChaptersFailed(code, msg)
                    }
                }

                override fun onError(handle: ExceptionHandle?) {}

                override fun onFinish() {}
            })
    }
}