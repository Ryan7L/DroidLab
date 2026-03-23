package com.ryan.wanandroid.module.mine.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.db.model.ReadLaterModel

/**
 * @author CuiZhen
 * @date 2019/5/23
 * GitHub: https://github.com/goweii
 */
interface ReadLaterView : BaseView {
    fun getReadLaterListSuccess(list: List<ReadLaterModel>)
    fun getReadLaterListFailed()
    fun removeReadLaterSuccess(link: String)
    fun removeReadLaterFailed()
    fun removeAllReadLaterSuccess()
    fun removeAllReadLaterFailed()
}