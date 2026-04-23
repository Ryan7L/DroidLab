package com.ryan.wanandroid.model.dto

/**
 *      {
 *                 "author": "",
 *                 "chapterId": 494,
 *                 "chapterName": "广场",
 *                 "courseId": 13,
 *                 "desc": "",
 *                 "envelopePic": "",
 *                 "id": 367507,
 *                 "link": "https://juejin.cn/post/7415663559318962214",
 *                 "niceDate": "1小时前",
 *                 "origin": "",
 *                 "originId": 31285,
 *                 "publishTime": 1776918474000,
 *                 "title": "Android局域网-WIFI直连Wi-Fi P2P，是一种允许设备之间直接连接的技术，无需传统的无线路由器或接入点。这 - 掘金",
 *                 "userId": 164173,
 *                 "visible": 0,
 *                 "zan": 0
 *             }
 *
 *
 *             注意: 当调用收藏站外文章的接口时，返回的 originId 为 -1，originId 代表的是你收藏之前的那篇文章本身的id； 但是收藏支持主动添加，这种情况下，没有originId则为-1
 *
 */
data class CollectedArticleDto(
    val author: String,
    val chapterId: Int,
    val chapterName: String,
    val courseId: Int,
    val desc: String,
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
)
