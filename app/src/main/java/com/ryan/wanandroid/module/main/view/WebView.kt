package com.ryan.wanandroid.module.main.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.module.main.model.CollectArticleEntity

interface WebView : BaseView {
    fun collectSuccess(entity: CollectArticleEntity)
    fun collectFailed(msg: String)
    fun uncollectSuccess(entity: CollectArticleEntity)
    fun uncollectFailed(msg: String)
    fun isAddedReadLaterSuccess(data: ReadLaterModel)
}