package per.goweii.wanandroid.data.remote.dto.developer

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 广告弹窗配置（`config/ad_popup.json`）。
 *
 * @property displayMode 展示频率：`0` 不显示，`1` 每天展示一次，`2` 每次启动时展示
 * @property showDateRanges 生效日期区间列表；为 `null` 时表示不限日期
 * @property duration 自动关闭倒计时时长（单位毫秒，对应 JSON `durationMs`）；`0` 表示不自动关闭或走默认策略
 * @property route 点击广告跳转的站内路由或外部链接
 */
@Serializable
data class AdvertDto(
    val displayMode: Int = 0,
    val showDateRanges: List<String>? = null,
    @SerialName("durationMs") val duration: Long = 0L,
    val route: String = "",
    val imageUrl: String = "",
)
