package com.ryan.wanandroid.module.mine.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.UpdateBean

interface AboutView : BaseView {
    fun updateSuccess(code: Int, data: UpdateBean, updateType: Int)
    fun updateFailed(code: Int, msg: String, updateType: Int)
    fun betaUpdateSuccess(code: Int, data: UpdateBean, updateType: Int)
    fun betaUpdateFailed(code: Int, msg: String, updateType: Int)
}