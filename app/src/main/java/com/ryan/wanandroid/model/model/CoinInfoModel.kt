package com.ryan.wanandroid.model.model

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
data class CoinInfoModel(
    val coinCount: Int,
    val nickname: String,
    val rank: String,
    val userId: Int,
    val level: Int,
    val username: String,
    var anim: Boolean = false
){

}