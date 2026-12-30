package per.goweii.wanandroid.domain.model.wan

/**
 * 导航分组领域模型（`navi/json`）。
 *
 * @property cid 分组 ID
 * @property name 分组名称（已解码 HTML 实体）
 * @property articles 该分组下的导航链接列表
 */
data class NavigationModel(
    val cid: Int,
    val name: String,
    val articles: List<ArticleModel>,
)
