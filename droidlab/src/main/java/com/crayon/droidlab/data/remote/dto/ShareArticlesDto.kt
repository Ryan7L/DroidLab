package com.crayon.droidlab.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * 用户分享文章列表响应
 *
 * 接口：`user/{id}/share_articles/{page}/json`
 *
 *      {
 *          "coinInfo": {
 *              "coinCount": 20,
 *              "rank": 1,
 *              "userId": 2,
 *              "username": "x**oyang"
 *          },
 *          "shareArticles": {
 *              "curPage": 1,
 *              "datas": [...],
 *              ...
 *          }
 *      }
 */
@Serializable
data class ShareArticlesDto(
    val coinInfo: CoinInfoDto = CoinInfoDto(),
    val shareArticles: PageDto<ArticleDto> = PageDto(
        curPage = 0,
        datas = emptyList(),
        offset = 0,
        over = true,
        pageCount = 0,
        size = 0,
        total = 0
    )
)
