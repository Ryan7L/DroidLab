package per.goweii.wanandroid.data.remote.dto.developer

import kotlinx.serialization.Serializable

/**
 * 开发者推荐位远程配置（`config/recommend.json`），包含首页顶部推荐轮播与文章底部推广位。
 */
@Serializable
data class RecommendDto(
    val banners: List<RecommendBannerDto> = emptyList(),
    val articleFooter: RecommendBannerDto = RecommendBannerDto(),
)

/**
 * 开发者推荐 Banner / 推广卡片条目。
 *
 * @property route 点击跳转的站内路由或目标 URL；为空时仅展示不跳转
 */
@Serializable
data class RecommendBannerDto(
    val title: String = "",
    val imageUrl: String = "",
    val route: String = "",
)
