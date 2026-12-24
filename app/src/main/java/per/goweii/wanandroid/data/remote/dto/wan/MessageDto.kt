package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 站内消息数据传输对象（`message/lg/readed_list/{page}/json`、`message/lg/unread_list/{page}/json`）。
 *
 * 注意：访问未读消息列表接口后，服务端会将该用户所有未读消息自动标记为已读。
 *
 * @property date 消息发送时间戳，单位毫秒
 * @property fullLink 完整跳转 URL（相对路径字段为 [link]）
 * @property isRead 已读标记：`1` 已读，`0` 未读
 */
@Serializable
data class MessageDto(
    val category: Int = 0,
    val date: Long = 0L,
    val fromUser: String = "",
    val fromUserId: Int = 0,
    val fullLink: String = "",
    val id: Int = 0,
    @SerialName("isRead") val isRead: Int = 0,
    val link: String = "",
    val message: String = "",
    val niceDate: String = "",
    val tag: String = "",
    val title: String = "",
    val userId: Int = 0,
)
