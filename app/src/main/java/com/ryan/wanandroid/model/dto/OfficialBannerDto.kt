package com.ryan.wanandroid.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 *      {
 *          "desc": "我们支持订阅啦~",
 *          "id": 30,
 *          "imagePath": "https://www.wanandroid.com/blogimgs/42da12d8-de56-4439-b40c-eab66c227a4b.png",
 *          "isVisible": 1,
 *          "order": 2,
 *          "title": "我们支持订阅啦~",
 *          "type": 0,
 *          "url": "https://www.wanandroid.com/blog/show/3352"
 *      }
 *
 */
@Serializable
data class OfficialBannerDto(
    val desc: String,
    val id: Int,
    @SerialName("imagePath")
    val imgUrl: String,
    @SerialName("isVisible")
    val visible: Int,
    val order: Int,
    val title: String,
    val url: String
)