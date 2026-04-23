package com.ryan.wanandroid.model.dto


/**
 *      {
 *          "coinInfo": {
 *            "coinCount": 87980,
 *            "level": 880,
 *            "nickname": "鸿洋",
 *            "rank": "23",
 *            "userId": 2,
 *            "username": "x**oyang"
 *          },
 *          "shareArticles": {
 *            "curPage": 1,
 *            "datas": [
 *
 *            ],
 *            "offset": 0,
 *            "over": false,
 *            "pageCount": 183,
 *            "size": 20,
 *            "total": 3646
 *          }
 *   }
 *
 */
data class UserProfileDto(
    val coinInfo: CoinInfoDto,
    val shareArticles: PageDto<ArticleDto>
)
