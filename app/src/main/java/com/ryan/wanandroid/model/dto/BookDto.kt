package com.ryan.wanandroid.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement

/**
 *      {
 *       "articleList": [],
 *       "author": "阮一峰",
 *       "children": [],
 *       "courseId": 13,
 *       "cover": "https://www.wanandroid.com/blogimgs/f1cb8d34-82c1-46f7-80fe-b899f56b69c1.png",
 *       "desc": "C 语言入门教程。",
 *       "id": 548,
 *       "lisense": "知识共享 署名-相同方式共享 3.0协议",
 *       "lisenseLink": "https://creativecommons.org/licenses/by-sa/3.0/deed.zh",
 *       "name": "C 语言入门教程_阮一峰",
 *       "order": 270000,
 *       "parentChapterId": 547,
 *       "type": 0,
 *       "userControlSetTop": false,
 *       "visible": 1
 *     }
 *
 */

@Serializable
data class BookDto(
    val id: Int,
    val articleList: JsonArray,
    val author: String,
    val children: JsonArray,
    val courseId: Int,
    val cover: String,
    val desc: String,
    @SerialName("lisense") val license: String,
    @SerialName("lisenseLink") val licenseLink: String,
    val name: String,
    val order: Int,
    val parentChapterId: Int,
    val type: Int,
    val userControlSetTop: Boolean,
    val visible: Int
)
