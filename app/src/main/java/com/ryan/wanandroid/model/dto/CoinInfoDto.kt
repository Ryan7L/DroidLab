package com.ryan.wanandroid.model.dto

import kotlinx.serialization.Serializable

/**
 *
 *      {
 *         "coinCount": 1383,
 *         "level": 14,
 *         "nickname": "",
 *         "rank": "2275",
 *         "userId": 164173,
 *         "username": "2**1378099"
 *     }
 */
@Serializable
data class CoinInfoDto(
    val coinCount: Int,
    val level: Int,
    val nickname: String,
    val rank: String,
    val userId: Int,
    val username: String,
) {
}