package per.goweii.wanandroid.data.remote.dto.developer

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import per.goweii.wanandroid.domain.model.common.DateRange

/**
 * 广告弹窗展示频率。
 */
enum class AdvertDisplayMode(val code: Int) {
    DO_NOT_SHOW(0),
    ONCE_OF_DAY(1),
    EVERY_TIME(2),
    ;

    companion object {
        fun fromCode(code: Int): AdvertDisplayMode =
            entries.firstOrNull { it.code == code } ?: DO_NOT_SHOW
    }
}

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
) {
    val mode: AdvertDisplayMode
        get() = AdvertDisplayMode.fromCode(displayMode)

    fun shouldShowAtNow(): Boolean {
        if (imageUrl.isBlank()) return false
        val ranges = DateRange.parse(showDateRanges) ?: return true
        return ranges.any { it.containsNow() }
    }
}
