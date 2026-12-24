package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 用户积分信息。
 *
 * 被以下接口复用：
 * - 个人信息 `user/lg/userinfo/json`（嵌套在 [UserInfoDto] 中）
 * - 分享人列表 `user/{id}/share_articles/{page}/json`（嵌套在 [ShareArticlesDto] 中）
 * - 积分排行榜 `coin/rank/{page}/json`
 * - 个人积分 `lg/coin/userinfo/json`
 *
 * 注意：`rank` 在实测中可能返回 `"1"`、`"24"` 或 `"9999+"`，因此保持 [String] 类型。
 */
@Serializable
data class CoinInfoDto(
    val coinCount: Int = 0,
    val level: Int = 0,
    val nickname: String = "",
    val rank: String = "",
    val userId: Int = 0,
    val username: String = "",
)
