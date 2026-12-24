package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 搜索热词数据传输对象（`hotkey/json`）。
 *
 * @property order 展示排序权重，数值越小越靠前
 * @property visible 可见性标识：`1` 展示，`0` 隐藏
 */
@Serializable
data class HotKeyDto(
    val id: Int = 0,
    val link: String = "",
    val name: String = "",
    val order: Int = 0,
    val visible: Int = 1,
)
