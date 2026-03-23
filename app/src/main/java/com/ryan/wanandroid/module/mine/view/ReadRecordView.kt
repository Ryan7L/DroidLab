package com.ryan.wanandroid.module.mine.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.db.model.ReadRecordModel

/**
 * @author CuiZhen
 * @date 2019/5/23
 * GitHub: https://github.com/goweii
 */
interface ReadRecordView : BaseView {
    fun getReadRecordListSuccess(list: List<ReadRecordModel>)
    fun getReadRecordListFailed()
    fun removeReadRecordSuccess(link: String)
    fun removeReadRecordFailed()
    fun removeAllReadRecordSuccess()
    fun removeAllReadRecordFailed()
}