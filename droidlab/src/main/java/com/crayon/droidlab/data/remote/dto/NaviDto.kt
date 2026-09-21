package com.crayon.droidlab.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * 导航数据传输对象
 *
 * 接口：`navi/json`
 *
 *      {
 *          "cid": 22,
 *          "name": "自定义View相关",
 *          "articles": [
 *              { "id": ..., "title": ..., "link": ..., ... }
 *          ]
 *      }
 *
 * 每个导航分类下包含一组文章列表，文章结构与 [ArticleDto] 一致。
 */
@Serializable
data class NaviDto(
    val cid: Int = 0,
    val name: String = "",
    val articles: List<ArticleDto> = emptyList()
)
