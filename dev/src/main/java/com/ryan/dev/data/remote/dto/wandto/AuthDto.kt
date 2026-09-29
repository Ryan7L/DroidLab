package com.ryan.dev.data.remote.dto.wandto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * 登录 / 注册响应数据传输对象
 *
 * 接口：
 * - `user/login`  (POST)
 * - `user/register` (POST)
 *
 *
 *          {
 *                  "admin": false,
 *                  "chapterTops": [],
 *                  "coinCount": 1687,
 *                  "collectIds": [31307, 31285],
 *                  "email": "",
 *                  "icon": "",
 *                  "id": 164173,
 *                  "nickname": "2931378099",
 *                  "password": "",
 *                  "publicName": "2931378099",
 *                  "token": "",
 *                  "type": 0,
 *                  "username": "2931378099"
 *          }
 *
 * 登录成功后服务端通过 Cookie 返回会话凭证，客户端需持久化 Cookie 以维持登录态。
 */
@Serializable
data class AuthDto(
    val admin: Boolean = false,
    val chapterTops: List<JsonElement> = emptyList(),
    val coinCount: Int = 0,
    val collectIds: List<Int> = emptyList(),
    val email: String = "",
    val icon: String = "",
    val id: Int = 0,
    val nickname: String = "",
    val password: String = "",
    val publicName: String = "",
    val token: String = "",
    val type: Int = 0,
    val username: String = ""
)
