package com.ryan.dev.data.remote.dto.wandto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 文章 / 项目通用数据传输对象
 *
 * 被以下接口复用：
 * - 首页文章列表 `article/list/{page}/json`
 * - 置顶文章 `article/top/json`
 * - 知识体系下的文章 `article/list/{page}/json?cid={cid}`
 * - 项目列表 `project/list/{page}/json?cid={cid}`
 * - 最新项目 `article/listproject/{page}/json`
 * - 搜索结果 `article/query/{page}/json`
 * - 问答列表 `wenda/list/{page}/json`
 * - 广场列表 `user_article/list/{page}/json`
 * - 公众号文章 `wxarticle/list/{id}/{page}/json`
 * - 收藏文章列表 `lg/collect/list/{page}/json`
 *
 *
 *          {
 *                  "adminAdd": false,
 *                  "apkLink": "",
 *                  "audit": 1,
 *                  "author": "张鸿洋",
 *                  "canEdit": false,
 *                  "chapterId": 543,
 *                  "chapterName": "Android技术周报",
 *                  "collect": false,
 *                  "courseId": 13,
 *                  "desc": "",
 *                  "descMd": "",
 *                  "envelopePic": "",
 *                  "fresh": false,
 *                  "host": "",
 *                  "id": 31818,
 *                  "isAdminAdd": false,
 *                  "link": "https://www.wanandroid.com/blog/show/3934",
 *                  "niceDate": "2026-09-16 00:00",
 *                  "niceShareDate": "2026-09-16 00:10",
 *                  "origin": "",
 *                  "prefix": "",
 *                  "projectLink": "",
 *                  "publishTime": 1789488000000,
 *                  "realSuperChapterId": 542,
 *                  "selfVisible": 0,
 *                  "shareDate": 1789488600000,
 *                  "shareUser": "",
 *                  "superChapterId": 543,
 *                  "superChapterName": "技术周报",
 *                  "tags": [],
 *                  "title": "Android 技术周刊",
 *                  "type": 0,
 *                  "userId": -1,
 *                  "visible": 1,
 *                  "zan": 0
 *          }
 *
 * 注意：除 id、link、title 外，其余字段均可能为 null，UI 层需做好空值容错。
 * author 与 shareUser 互斥——分享类文章 author 为 null，原创类文章 shareUser 为空串。
 */
@Serializable
data class ArticleDto(
    val adminAdd: Boolean = false,
    val apkLink: String? = "",
    val audit: Int = 1,
    val author: String? = "",
    val canEdit: Boolean = false,
    val chapterId: Int = 0,
    val chapterName: String? = "",
    val collect: Boolean = false,
    val courseId: Int = 13,
    val desc: String? = "",
    @SerialName("descMd") val descMd: String? = "",
    val envelopePic: String? = "",
    val fresh: Boolean = false,
    val host: String? = "",
    val id: Int = 0,
    val isAdminAdd: Boolean = false,
    val link: String = "",
    val niceDate: String? = "",
    val niceShareDate: String? = "",
    val origin: String? = "",
    val prefix: String? = "",
    val projectLink: String? = "",
    val publishTime: Long = 0L,
    val realSuperChapterId: Int = 0,
    val selfVisible: Int = 0,
    val shareDate: Long = 0L,
    val shareUser: String? = "",
    val superChapterId: Int = 0,
    val superChapterName: String? = "",
    val tags: List<TagDto> = emptyList(),
    val title: String = "",
    val type: Int = 0,
    val userId: Int = 0,
    val visible: Int = 1,
    val zan: Int = 0
)
