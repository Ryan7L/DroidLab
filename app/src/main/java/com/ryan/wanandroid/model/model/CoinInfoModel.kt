package com.ryan.wanandroid.model.model

data class CoinInfoModel(
    var anim: Boolean,
    var rank: String,
    var userId: Int,
    var username: String,
    var coinCount: Int,
    val level: Int
) {
}