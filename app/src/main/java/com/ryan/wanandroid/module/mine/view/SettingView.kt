package com.ryan.wanandroid.module.mine.view

import com.ryan.droidlab.core.base.BaseView
import per.goweii.rxhttp.request.base.BaseBean

/**
 * @author CuiZhen
 * @date 2019/5/19
 * GitHub: https://github.com/goweii
 */
interface SettingView : BaseView {
    fun logoutSuccess(code: Int, data: BaseBean)
    fun logoutFailed(code: Int, msg: String)
    fun getCacheSizeSuccess(size: String)
}