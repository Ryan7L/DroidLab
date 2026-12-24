package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 用户分享文章列表响应（`user/{id}/share_articles/{page}/json`、`user/lg/private_articles/{page}/json`）。
 *
 * @property coinInfo 分享人的积分与等级概要
 * @property shareArticles 分享文章分页列表（1-based 分页）
 */
@Serializable
data class ShareArticlesDto(
    val coinInfo: CoinInfoDto = CoinInfoDto(),
    val shareArticles: PageDto<ArticleDto> = PageDto(),
)
