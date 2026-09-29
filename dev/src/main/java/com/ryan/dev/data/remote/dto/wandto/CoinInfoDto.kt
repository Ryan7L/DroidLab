package com.ryan.dev.data.remote.dto.wandto

import kotlinx.serialization.Serializable

/**
 * 用户积分信息
 *
 * 被以下接口复用：
 * - 个人信息 `user/lg/userinfo/json`（嵌套在 [UserInfoDto] 中）
 * - 分享人列表 `user/{id}/share_articles/{page}/json`（嵌套在 [ShareArticlesDto] 中）
 * - 积分排行榜 `coin/rank/{page}/json`（顶层字段）
 * - 个人积分 `lg/coin/userinfo/json`（顶层字段）
 *
 *
 *          {
 *                  "coinCount": 36662,
 *                  "level": 367,
 *                  "nickname": "",
 *                  "rank": "3",
 *                  "userId": 2,
 *                  "username": "x**oyang"
 *          }
 *
 * 注意：积分和排名可能不是实时更新的，每天更新一次。
 * rank 在排行榜接口中为 String，其他场景可能为 Int，使用时注意类型兼容。
 */
@Serializable
data class CoinInfoDto(
    val coinCount: Int = 0,
    val level: Int = 0,
    val nickname: String = "",
    val rank: String = "",
    val userId: Int = 0,
    val username: String = ""
)
