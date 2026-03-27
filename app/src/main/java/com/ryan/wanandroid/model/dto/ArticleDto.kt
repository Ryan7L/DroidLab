package com.ryan.wanandroid.model.dto

import com.ryan.droidlab.model.dto.ArticleTagDto
import kotlinx.serialization.Serializable

/**
 *
 *      {
 *         "adminAdd": false,
 *         "apkLink": "",
 *         "audit": 1,
 *         "author": "",
 *         "canEdit": false,
 *         "chapterId": 502,
 *         "chapterName": "自助",
 *         "collect": false,
 *         "courseId": 13,
 *         "desc": "",
 *         "descMd": "",
 *         "envelopePic": "",
 *         "fresh": false,
 *         "host": "",
 *         "id": 31221,
 *         "isAdminAdd": false,
 *         "link": "https://juejin.cn/post/7610638998130720814",
 *         "niceDate": "2026-03-01 20:35",
 *         "niceShareDate": "2026-03-01 20:31",
 *         "origin": "",
 *         "prefix": "",
 *         "projectLink": "",
 *         "publishTime": 1772368536000,
 *         "realSuperChapterId": 493,
 *         "selfVisible": 0,
 *         "shareDate": 1772368262000,
 *         "shareUser": "鸿洋",
 *         "superChapterId": 494,
 *         "superChapterName": "广场Tab",
 *         "tags": [
 *
 *         ],
 *         "title": "Android17大屏适配 没得商量了",
 *         "type": 0,
 *         "userId": 2,
 *         "visible": 1,
 *         "zan": 0
 *       }
 */

@Serializable
data class ArticleDto(
    val adminAdd: Boolean,
    val apkLink: String,
    val audit: Int,
    val author: String,
    val canEdit: Boolean,
    val chapterId: Int,
    val chapterName: String,
    val collect: Boolean,
    val courseId: Int,
    val desc: String,
    val descMd: String,
    val envelopePic: String,
    val fresh: Boolean,
    val host: String,
    val id: Int,
    val isAdminAdd: Boolean,
    val link: String,
    val niceDate: String,
    val niceShareDate: String,
    val origin: String,
    val prefix: String,
    val projectLink: String,
    val publishTime: Long,
    val realSuperChapterId: Int,
    val selfVisible: Int,
    val shareDate: Long?,
    val shareUser: String,
    val superChapterId: Int,
    val superChapterName: String,
    val tags: List<ArticleTagDto>,
    val title: String,
    val type: Int,
    val userId: Int,
    val visible: Int,
    val zan: Int
)
