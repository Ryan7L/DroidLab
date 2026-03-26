package com.ryan.wanandroid.model.dto

import kotlinx.serialization.Serializable

/**
 *          {
 *                 "author": "",
 *                 "chapterId": 502,
 *                 "chapterName": "自助",
 *                 "courseId": 13,
 *                 "desc": "",
 *                 "envelopePic": "",
 *                 "id": 366808,
 *                 "link": "https://juejin.cn/post/7621083268540497970",
 *                 "niceDate": "7分钟前",
 *                 "origin": "",
 *                 "originId": 31325,
 *                 "publishTime": 1774492449000,
 *                 "title": "Android Studio 是如何预览 Compose 的",
 *                 "userId": 164173,
 *                 "visible": 0,
 *                 "zan": 0
 *             }
 *
 */
@Serializable
data class CollectArticleDto(
    val author: String,
    val chapterId: Int,
    val chapterName: String,
    val desc: String,
    val courseId: Int,
    val envelopePic: String,
    val id: Int,
    val link: String,
    val niceDate: String,
    val origin: String,
    val originId: Int,
    val publishTime: Long,
    val title: String,
    val userId: Int,
    val visible: Int,
    val zan: Int
) {}