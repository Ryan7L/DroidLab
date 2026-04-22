package com.ryan.wanandroid.oldModel.bean

/**
 *      {
 *                 "coinCount": 21,
 *                 "date": 1776822358000,
 *                 "desc": "2026-04-22 09:45:58 签到 , 积分：12 + 9",
 *                 "id": 942682,
 *                 "reason": "签到",
 *                 "type": 1,
 *                 "userId": 164173,
 *                 "userName": "2931378099"
 *             }
 *
 */
data class CoinRecordBean(
    val coinCount: Int,
    val date: Long,
    val desc: String,
    val id: Int,
    val reason: String,
    val type: Int,
    val userId: Int,
    val userName: String
)
