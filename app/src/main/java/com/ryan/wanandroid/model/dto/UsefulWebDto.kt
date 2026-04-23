package com.ryan.wanandroid.model.dto

/**
 *        {
 *          "category": "源码",
 *          "icon": "",
 *          "id": 22,
 *          "link": "https://www.androidos.net.cn/sourcecode",
 *          "name": "androidos",
 *          "order": 11,
 *          "visible": 1
 *     }
 *
 */
data class UsefulWebDto(
    val category: String,
    val icon: String,
    val id: Int,
    val link: String,
    val name: String,
    val order: Int,
    val visible: Int
)
