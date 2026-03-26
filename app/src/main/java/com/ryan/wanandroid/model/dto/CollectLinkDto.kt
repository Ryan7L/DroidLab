package com.ryan.wanandroid.model.dto

import kotlinx.serialization.Serializable

/**
 *          {
 *             "desc": "",
 *             "icon": "",
 *             "id": 103140,
 *             "link": "https://github.com/goweii/RxHttp",
 *             "name": "goweii/RxHttp",
 *             "order": 0,
 *             "userId": 164173,
 *             "visible": 1
 *         }
 *
 */
@Serializable
data class CollectLinkDto(
    val desc: String,
    val icon: String,
    val id: Int,
    val link: String,
    val name: String,
    val order: Int,
    val userId: Int,
    val visible: Int
)