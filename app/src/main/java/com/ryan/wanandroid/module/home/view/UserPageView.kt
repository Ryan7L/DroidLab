package com.ryan.wanandroid.module.home.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.UserPageBean

/**
 * @author CuiZhen
 * @date 2019/10/3
 * GitHub: https://github.com/goweii
 */
interface UserPageView : BaseView {
    fun getUserPageSuccess(code: Int, data: UserPageBean)
    fun getUserPageFailed(code: Int, msg: String)
}