package com.crayon.droidlab.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * 搜索热词数据传输对象
 *
 * 接口：`hotkey/json`
 *
 *      {
 *          "id": 6,
 *          "link": "",
 *          "name": "面试",
 *          "order": 1,
 *          "visible": 1
 *      }
 */
@Serializable
data class HotKeyDto(
    val id: Int = 0,
    val link: String = "",
    val name: String = "",
    val order: Int = 0,
    val visible: Int = 1
)
