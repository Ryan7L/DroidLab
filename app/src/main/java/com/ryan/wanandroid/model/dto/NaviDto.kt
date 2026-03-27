package com.ryan.droidlab.model.dto

import com.ryan.wanandroid.model.dto.ArticleDto
import kotlinx.serialization.Serializable

/**
 * {
 *       "articles": [
 *         {
 *           "adminAdd": false,
 *           "apkLink": "",
 *           "audit": 1,
 *           "author": "小编",
 *           "canEdit": false,
 *           "chapterId": 272,
 *           "chapterName": "常用网站",
 *           "collect": false,
 *           "courseId": 13,
 *           "desc": "",
 *           "descMd": "",
 *           "envelopePic": "",
 *           "fresh": false,
 *           "host": "",
 *           "id": 1848,
 *           "isAdminAdd": false,
 *           "link": "https://developers.google.cn/",
 *           "niceDate": "2018-01-07 18:59",
 *           "niceShareDate": "未知时间",
 *           "origin": "",
 *           "prefix": "",
 *           "projectLink": "",
 *           "publishTime": 1515322795000,
 *           "realSuperChapterId": 0,
 *           "selfVisible": 0,
 *           "shareDate": null,
 *           "shareUser": "",
 *           "superChapterId": 0,
 *           "superChapterName": "",
 *           "tags": [
 *
 *           ],
 *           "title": "Google开发者",
 *           "type": 0,
 *           "userId": -1,
 *           "visible": 0,
 *           "zan": 0
 *         },
 *         ...
 *       ],
 *       "cid": 272,
 *       "name": "常用网站"
 *     }
 *
 */

@Serializable
data class NaviDto(
    val articles: List<ArticleDto>,
    val cid: Int,
    val name: String
) {
}