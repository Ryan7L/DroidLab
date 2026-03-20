package com.ryan.wanandroid.module.project.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.ChapterBean

interface ProjectView : BaseView {

    fun getProjectChaptersSuccess(code: Int, data: List<ChapterBean>?)

    fun getProjectChaptersFailed(code: Int, msg: String?)
}