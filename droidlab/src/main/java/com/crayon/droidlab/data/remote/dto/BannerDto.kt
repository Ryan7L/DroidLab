package com.crayon.droidlab.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * 首页 Banner 数据传输对象
 *
 * 接口：`banner/json`
 *
 *      {
 *          "desc": "我们支持订阅啦~",
 *          "id": 30,
 *          "imagePath": "https://www.wanandroid.com/blogimgs/42da12d8-...png",
 *          "isVisible": 1,
 *          "order": 2,
 *          "title": "我们支持订阅啦~",
 *          "type": 0,
 *          "url": "https://www.wanandroid.com/blog/show/3352"
 *      }
 */
@Serializable
data class BannerDto(
    val desc: String = "",
    val id: Int = 0,
    val imagePath: String = "",
    val isVisible: Int = 1,
    val order: Int = 0,
    val title: String = "",
    val type: Int = 0,
    val url: String = ""
)
