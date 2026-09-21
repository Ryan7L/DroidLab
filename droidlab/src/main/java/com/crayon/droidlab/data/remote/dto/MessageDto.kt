package com.crayon.droidlab.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 站内消息数据传输对象
 *
 * 接口：
 * - 已读消息 `message/lg/readed_list/{page}/json`（需登录）
 * - 未读消息 `message/lg/unread_list/{page}/json`（需登录）
 *
 *
 *          {
 *                  "category": 1,
 *                  "date": 1624857600000,
 *                  "fromUser": "",
 *                  "fromUserId": 0,
 *                  "id": 1,
 *                  "isRead": 1,
 *                  "link": "",
 *                  "message": "",
 *                  "niceDate": "2021-06-28 00:00",
 *                  "tag": "",
 *                  "title": "",
 *                  "userId": 164173
 *          }
 *
 * 注意：访问未读消息列表接口后，所有消息会被标记为已读。
 */
@Serializable
data class MessageDto(
    val category: Int = 0,
    val date: Long = 0L,
    val fromUser: String = "",
    val fromUserId: Int = 0,
    val id: Int = 0,
    @SerialName("isRead") val isRead: Int = 0,
    val link: String = "",
    val message: String = "",
    val niceDate: String = "",
    val tag: String = "",
    val title: String = "",
    val userId: Int = 0
)
