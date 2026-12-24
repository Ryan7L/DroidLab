package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 工具列表数据传输对象（`tools/list/json`）。
 *
 * @property isNew 新上线标记：`1` 表示新工具
 * @property order 排序权重，数值越小越靠前
 * @property showInTab 是否在导航 Tab 展示：`1` 展示，`0` 仅在列表页展示
 * @property visible 可见性标识：`1` 可见，`0` 隐藏
 */
@Serializable
data class ToolDto(
    val desc: String = "",
    val icon: String = "",
    val id: Int = 0,
    val isNew: Int = 0,
    val link: String = "",
    val name: String = "",
    val order: Int = 0,
    val showInTab: Int = 0,
    val tabName: String = "",
    val visible: Int = 1,
)
