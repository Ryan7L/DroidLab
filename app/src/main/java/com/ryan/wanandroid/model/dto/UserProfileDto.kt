package com.ryan.wanandroid.model.dto

import kotlinx.serialization.Serializable

/**
 *      {
 *         "coinInfo": {
 *             "coinCount": 1383,
 *             "level": 14,
 *             "nickname": "",
 *             "rank": "2275",
 *             "userId": 164173,
 *             "username": "2**1378099"
 *         },
 *         "collectArticleInfo": {
 *             "count": 6
 *         },
 *         "userInfo": {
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
 *     }
 *
 */
@Serializable
data class UserProfileDto(
    val coinInfo: CoinInfoDto,
    val collectArticleInfo: CollectArticleInfoDto,
    val userInfo: UserInfoDto

) {
}

@Serializable
data class CollectArticleInfoDto(val count: Int)