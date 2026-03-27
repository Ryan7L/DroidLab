package com.ryan.wanandroid.model.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 *
 *
 *          {
 *             "admin": false,
 *             "chapterTops": [],
 *             "coinCount": 1383,
 *             "collectIds": [
 *                 29136,
 *                 30014,
 *                 31190,
 *                 31225,
 *                 31180,
 *                 31238
 *             ],
 *             "email": "",
 *             "icon": "",
 *             "id": 164173,
 *             "nickname": "2931378099",
 *             "password": "",
 *             "publicName": "2931378099",
 *             "token": "",
 *             "type": 0,
 *             "username": "2931378099"
 *         }
 */
@Serializable
data class UserInfoDto(
    val admin: Boolean,
    val chapterTops: List<JsonElement>,
    val coinCount: Int,
    val collectIds: List<Int>,
    val email: String,
    val icon: String,
    val id: Int,
    val nickname: String,
    val password: String,
    val publicName: String,
    val token: String,
    val type: Int,
    val username: String

)
