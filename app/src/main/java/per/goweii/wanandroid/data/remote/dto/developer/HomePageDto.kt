package per.goweii.wanandroid.data.remote.dto.developer

import kotlinx.serialization.Serializable

/**
 * 首页外观与节日主题远程配置（`config/home.json`）。
 *
 * @property toolbarBgColor 十六进制色值字符串；为空字符串时沿用默认主题色
 * @property secondFloorBgBlur 二楼背景高斯模糊半径；`0.0` 表示不启用模糊
 * @property enableDateRanges 配置生效日期区间列表；为 `null` 时表示不限日期
 */
@Serializable
data class HomePageDto(
    val homeTitle: String? = null,
    val toolbarBgColor: String = "",
    val toolbarBgUrl: String = "",
    val secondFloorBgUrl: String = "",
    val secondFloorBgBlur: Double = 0.0,
    val enableDateRanges: List<String>? = null,
)
