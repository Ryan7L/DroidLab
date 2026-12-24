package per.goweii.wanandroid.domain.model.wan

/**
 * 我的收藏文章条目领域模型：
 * - [collectId] 为服务端收藏记录 ID（取消收藏接口 `lg/uncollect/{id}/json` 必传）；
 * - [originId] 为原站内文章 ID（站外收藏固定为 `-1`）。
 */
data class CollectedArticleModel(
    val collectId: Int,
    val originId: Int,
    val article: ArticleModel,
)

/**
 * 收藏网址领域模型（`lg/collect/usertools/json`）。
 */
data class CollectWebsiteModel(
    val id: Int,
    val name: String,
    val link: String,
    val desc: String = "",
    val icon: String = "",
)
