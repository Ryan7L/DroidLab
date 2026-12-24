package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 常用网站 / 收藏网站数据传输对象（`friend/json`、`lg/collect/usertools/json` 等）。
 *
 * @property order 排序权重，数值越小越靠前
 * @property userId 个人收藏网站场景下的所属用户 ID，公开常用网站通常为 `0`
 * @property visible 可见性标识：`1` 可见，`0` 隐藏
 */
@Serializable
data class FriendLinkDto(
    val category: String = "",
    val desc: String = "",
    val icon: String = "",
    val id: Int = 0,
    val link: String = "",
    val name: String = "",
    val order: Int = 0,
    val userId: Int = 0,
    val visible: Int = 1,
)
