package com.ryan.wanandroid.model.dto

import com.ryan.wanandroid.model.dto.ArticleDto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 *      {
 *        "articleList": [
 *
 *        ],
 *        "author": "",
 *        "children": [
 *          {
 *            "articleList": [
 *
 *            ],
 *            "author": "",
 *            "children": [
 *
 *            ],
 *            "courseId": 13,
 *            "cover": "",
 *            "desc": "",
 *            "id": 60,
 *            "lisense": "",
 *            "lisenseLink": "",
 *            "name": "Android Studio相关",
 *            "order": 1000,
 *            "parentChapterId": 150,
 *            "type": 0,
 *            "userControlSetTop": false,
 *            "visible": 1
 *          },
 *          {
 *            "articleList": [
 *
 *            ],
 *            "author": "",
 *            "children": [
 *
 *            ],
 *            "courseId": 13,
 *            "cover": "",
 *            "desc": "",
 *            "id": 169,
 *            "lisense": "",
 *            "lisenseLink": "",
 *            "name": "gradle",
 *            "order": 1001,
 *            "parentChapterId": 150,
 *            "type": 0,
 *            "userControlSetTop": false,
 *            "visible": 1
 *          },
 *          {
 *            "articleList": [
 *
 *            ],
 *            "author": "",
 *            "children": [
 *
 *            ],
 *            "courseId": 13,
 *            "cover": "",
 *            "desc": "",
 *            "id": 269,
 *            "lisense": "",
 *            "lisenseLink": "",
 *            "name": "官方发布",
 *            "order": 1002,
 *            "parentChapterId": 150,
 *            "type": 0,
 *            "userControlSetTop": false,
 *            "visible": 1
 *          },
 *          {
 *            "articleList": [
 *
 *            ],
 *            "author": "",
 *            "children": [
 *
 *            ],
 *            "courseId": 13,
 *            "cover": "",
 *            "desc": "",
 *            "id": 529,
 *            "lisense": "",
 *            "lisenseLink": "",
 *            "name": "90-120hz",
 *            "order": 1003,
 *            "parentChapterId": 150,
 *            "type": 0,
 *            "userControlSetTop": false,
 *            "visible": 1
 *          }
 *        ],
 *        "courseId": 13,
 *        "cover": "",
 *        "desc": "",
 *        "id": 150,
 *        "lisense": "",
 *        "lisenseLink": "",
 *        "name": "开发环境",
 *        "order": 1,
 *        "parentChapterId": 0,
 *        "type": 0,
 *        "userControlSetTop": false,
 *        "visible": 1
 *      }
 *
 */

@Serializable
data class ChapterDto(
    val articleList: List<ArticleDto>,
    val author: String,
    val children: List<ChapterDto>,
    val courseId: Int,
    val cover: String,
    val desc: String,
    val id: Int,
    @SerialName("lisense") val license: String,
    @SerialName("lisenseLink") val licenseLink: String,
    val name: String,
    val order: Int,
    val parentChapterId: Int,
    val type: Int,
    val userControlSetTop: Boolean,
    val visible: Int

) {

}