package com.ryan.wanandroid.model.dto

import com.ryan.wanandroid.model.dto.UserInfoDto

/**
 *      {
 *         "coinInfo": {
 *             "coinCount": 1665,
 *             "level": 17,
 *             "nickname": "",
 *             "rank": "1881",
 *             "userId": 164173,
 *             "username": "2**1378099"
 *         },
 *         "collectArticleInfo": {
 *             "count": 2
 *         },
 *         "userInfo": {
 *             "admin": false,
 *             "chapterTops": [],
 *             "coinCount": 1665,
 *             "collectIds": [
 *                 31307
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
data class PersonalUserProfileDto(
    val coinInfo: CoinInfoDto,
    val collectArticleInfo: CollectArticleInfoDto,
    val userInfo: UserInfoDto
){
    data class CollectArticleInfoDto(val count: Int)
}
