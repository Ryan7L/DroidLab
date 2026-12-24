package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 首页 Banner 数据传输对象（`banner/json`）。
 *
 * @property isVisible 可见性标识：`1` 展示，`0` 隐藏
 * @property order 展示排序权重，数值越小越靠前
 * @property type Banner 业务类型标识，`0` 为默认类型
 */
@Serializable
data class BannerDto(
    val desc: String = "",
    val id: Int = 0,
    val imagePath: String = "",
    val isVisible: Int = 1,
    val order: Int = 0,
    val title: String = "",
    val type: Int = 0,
    val url: String = "",
)
