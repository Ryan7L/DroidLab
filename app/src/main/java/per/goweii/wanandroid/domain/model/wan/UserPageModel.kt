package per.goweii.wanandroid.domain.model.wan

/**
 * 用户主页积分与基础资料摘要模型。
 */
data class UserCoinModel(
    val userId: Int = 0,
    val username: String = "",
    val coinCount: Int = 0,
    val rank: String = "",
    val level: Int = 0,
)

/**
 * 指定用户分享主页分页响应模型。
 */
data class UserPageModel(
    val coinInfo: UserCoinModel,
    val shareArticles: PageModel<ArticleModel>,
)
