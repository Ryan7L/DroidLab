package com.ryan.dev.data.remote.dto.wandto

import com.ryan.dev.data.remote.dto.AuthDto
import com.ryan.dev.data.remote.dto.CoinInfoDto
import kotlinx.serialization.Serializable

/**
 * 用户详细信息
 *
 * 接口：`user/lg/userinfo/json`（需登录）
 *
 *      {
 *          "coinInfo": {
 *              "coinCount": 36662,
 *              "level": 367,
 *              "nickname": "",
 *              "rank": "3",
 *              "userId": 2,
 *              "username": "x**oyang"
 *          },
 *          "userInfo": {
 *              "admin": false,
 *              "chapterTops": [],
 *              "coinCount": 36662,
 *              "collectIds": [ ... ],
 *              "email": "623565791@qq.com",
 *              "icon": "",
 *              "id": 2,
 *              "nickname": "鸿洋",
 *              "password": "",
 *              "publicName": "鸿洋",
 *              "token": "",
 *              "type": 0,
 *              "username": "xiaoyang"
 *          }
 *      }
 */
@Serializable
data class UserInfoDto(
    val coinInfo: CoinInfoDto = CoinInfoDto(),
    val userInfo: AuthDto = AuthDto()
)