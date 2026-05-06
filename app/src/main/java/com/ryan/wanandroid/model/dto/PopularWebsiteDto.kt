package com.ryan.wanandroid.model.dto

import kotlinx.serialization.Serializable

/**
 *      {
 *       "category": "源码",
 *       "icon": "",
 *       "id": 22,
 *       "link": "https://www.androidos.net.cn/sourcecode",
 *       "name": "androidos",
 *       "order": 11,
 *       "visible": 1
 *     }
 *
 */
@Serializable
data class PopularWebsiteDto(
    val category: String,
    val icon: String,
    val link: String,
    val name: String,
    val order: Int,
    val visible: Int
)
