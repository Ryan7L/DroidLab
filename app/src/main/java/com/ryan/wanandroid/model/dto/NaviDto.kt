package com.ryan.wanandroid.model.dto

/**
 *         {
 *              "articles": [...],
 *              "cid": 272,
 *              "name": "常用网站"
 *      }
 *
 */
data class NaviDto(
    val articles: List<ArticleDto>,
    val cid: Int,
    val name: String
)
