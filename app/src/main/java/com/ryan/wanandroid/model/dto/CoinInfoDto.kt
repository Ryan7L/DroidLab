package com.ryan.wanandroid.model.dto
/**
 *       {
 *         "coinCount": 1665,
 *         "level": 17,
 *         "nickname": "",
 *         "rank": "1881",
 *         "userId": 164173,
 *         "username": "2**1378099"
 *     }
 *
 */
data class CoinInfoDto(
    val coinCount: Int,
    val level: Int,
    val nickname: String,
    val rank: String,
    val userId: Int,
    val username: String
)
