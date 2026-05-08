package com.ryan.wanandroid.model.dto

import kotlinx.serialization.Serializable

/**
 *      {
 *          "articleList": [],
 *          "author": "",
 *          "children": [],
 *          "courseId": 13,
 *          "cover": "",
 *          "desc": "",
 *          "id": 408,
 *          "lisense": "",
 *          "lisenseLink": "",
 *          "name": "鸿洋",
 *          "order": 190000,
 *          "parentChapterId": 407,
 *          "type": 0,
 *          "userControlSetTop": false,
 *          "visible": 1
 *     }
 *
 */
@Serializable
data class ChapterDto(
    val articleList: List<ArticleDto>,
    val author:String,
    val children: List<ChapterDto>,
    val courseId: Int,
    val cover: String,
    val desc: String,
    val id: Int,
    val lisense: String,
    val lisenseLink: String,
    val name: String,
    val order: Int,
    val parentChapterId: Int,
    val type: Int,
    val userControlSetTop: Boolean,
    val visible: Int
)
