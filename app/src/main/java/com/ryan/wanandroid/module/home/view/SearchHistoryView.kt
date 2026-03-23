package com.ryan.wanandroid.module.home.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.home.model.HotKeyBean

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
interface SearchHistoryView : BaseView {
    fun getHotKeyListSuccess(code: Int, data: List<HotKeyBean>)
    fun getHotKeyListFail(code: Int, msg: String)
}