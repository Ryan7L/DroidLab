package per.goweii.wanandroid.feature.explore

import per.goweii.wanandroid.core.base.BaseView

interface ExploreView : BaseView {
    fun getDailyNewsSuccess(platform: DailyNewsPlatform, data: List<DailyNewsBean>)
    fun getDailyFailed(platform: DailyNewsPlatform)
}