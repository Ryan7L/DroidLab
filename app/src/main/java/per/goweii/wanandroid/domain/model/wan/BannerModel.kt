package per.goweii.wanandroid.domain.model.wan

/**
 * 首页轮播 Banner 领域模型（兼容玩安卓主站轮播、开发者运营 Banner 与尾部占位项）。
 */
data class BannerModel(
    val imgUrl: String,
    val title: String,
    /** 点击跳转目标（网页 URL 或应用内路由）。 */
    val route: String,
    /** 是否来自开发者远端配置下发的运营 Banner（区别于玩安卓主站轮播）。 */
    val isDeveloperBanner: Boolean = false,
    /** 是否为轮播尾部占位项（用于滑动末尾提示或特殊交互）。 */
    val isFooter: Boolean = false
)