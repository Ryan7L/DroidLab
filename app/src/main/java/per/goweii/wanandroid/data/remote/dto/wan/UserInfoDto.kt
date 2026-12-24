package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 用户详细信息（`user/lg/userinfo/json`，需登录）。
 *
 * 实测响应包含三部分：
 * - `coinInfo`: 积分与排名概要
 * - `collectArticleInfo`: 收藏文章统计（`count`）
 * - `userInfo`: 账号基础信息
 */
@Serializable
data class UserInfoDto(
    val coinInfo: CoinInfoDto = CoinInfoDto(),
    val collectArticleInfo: CollectArticleInfoDto = CollectArticleInfoDto(),
    val userInfo: AuthDto = AuthDto(),
)

/**
 * 用户收藏文章统计概要。
 */
@Serializable
data class CollectArticleInfoDto(
    val count: Int = 0,
)
