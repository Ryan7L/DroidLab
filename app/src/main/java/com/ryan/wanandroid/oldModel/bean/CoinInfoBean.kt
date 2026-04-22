package com.ryan.wanandroid.oldModel.bean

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
data class CoinInfoBean(
    val coinCount: Int,
    val level: Int,
    val nickname: String,
    val rank: String,
    val userId: Int,
    val username: String
){
    @JvmField
    @Transient
    var anim = false
}
