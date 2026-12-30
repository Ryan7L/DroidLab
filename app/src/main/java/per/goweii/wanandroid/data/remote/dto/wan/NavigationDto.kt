package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 导航分类数据传输对象（`navi/json`）。
 *
 * @property cid 导航分组 ID
 */
@Serializable
data class NavigationDto(
    val cid: Int = 0,
    val name: String = "",
    val articles: List<ArticleDto> = emptyList(),
)
