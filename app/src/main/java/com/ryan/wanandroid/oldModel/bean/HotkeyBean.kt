package com.ryan.wanandroid.oldModel.bean

/**
 *      {
 *          "id": 6,
 *          "link": "",
 *          "name": "面试",
 *          "order": 1,
 *          "visible": 1
 *     }
 *
 *
 */
data class HotKeyBean(
    val id: Int,
    val link: String,
    val order: Int,
    val visible: Int,
    val name: String
) {
}