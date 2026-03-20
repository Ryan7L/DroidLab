package com.ryan.wanandroid.module.explore

import com.ryan.droidlab.core.base.BaseView

interface ExploreView : BaseView {
    fun getDailyNewsSuccess(data: List<DailyNewsBean>)
    fun getDailyFailed()
}