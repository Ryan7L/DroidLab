package com.crayon.droidlab.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * 常用网站数据传输对象
 *
 * 接口：`friend/json`
 *
 *      {
 *          "category": "源码",
 *          "icon": "",
 *          "id": 22,
 *          "link": "https://www.androidos.net.cn/sourcecode",
 *          "name": "androidos",
 *          "order": 11,
 *          "visible": 1
 *      }
 */
@Serializable
data class FriendLinkDto(
    val category: String = "",
    val icon: String = "",
    val id: Int = 0,
    val link: String = "",
    val name: String = "",
    val order: Int = 0,
    val visible: Int = 1
)
