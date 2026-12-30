package per.goweii.wanandroid.domain.model.wan

import androidx.core.net.toUri
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 站内消息领域模型。
 */
data class MessageModel(
    val id: Int,
    val category: Int,
    val date: Long,
    val fromUser: String,
    val fromUserId: Int,
    val fullLink: String,
    val isRead: Boolean,
    val link: String,
    val rawMessage: String,
    val displayMessage: String,
    val niceDate: String,
    val tag: String,
    val title: String,
    val userId: Int,
) {
    /** 构造附带定位参数的评论直达链接，完整保留原版跳转高亮定位能力。 */
    fun buildTargetLink(): String {
        if (fullLink.isBlank()) return link
        val formattedDate = SimpleDateFormat("yyyy_MM_dd_HH_mm_ss", Locale.US).format(Date(date))
        val keywords = rawMessage
            .substring(0, rawMessage.length.coerceAtMost(20))
            .split(' ')
            .joinToString(",")
        return fullLink.toUri()
            .buildUpon()
            .appendQueryParameter("fid", fromUserId.toString())
            .appendQueryParameter("date", formattedDate)
            .appendQueryParameter("message", rawMessage)
            .appendQueryParameter("scrollToKeywords", keywords)
            .build()
            .toString()
    }
}
