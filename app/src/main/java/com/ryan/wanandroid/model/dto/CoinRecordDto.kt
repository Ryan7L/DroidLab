package com.ryan.wanandroid.model.dto

import kotlinx.serialization.Serializable


/**
 *          {
 *                 "coinCount": 37,
 *                 "date": 1773625520000,
 *                 "desc": "2026-03-16 09:45:20 签到 , 积分：11 + 26",
 *                 "id": 939764,
 *                 "reason": "签到",
 *                 "type": 1,
 *                 "userId": 164173,
 *                 "userName": "2931378099"
 *             },
 *
 */
@Serializable
data class CoinRecordDto(
    val coinCount: Int,
    val date: Long,
    val desc: String,
    val reason: String,
    val type: Int,
    val userId: Int,
    val userName: String
)
