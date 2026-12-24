package per.goweii.wanandroid.feature.main.model

import androidx.annotation.DrawableRes

/**
 * 主界面底部导航 Tab 数据模型。
 */
data class MainTabItem(
    val name: String,
    @DrawableRes val iconRes: Int,
    var msgCount: Int = -1,
)
