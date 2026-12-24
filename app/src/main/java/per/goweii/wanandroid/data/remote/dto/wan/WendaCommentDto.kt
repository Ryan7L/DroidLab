package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 问答评论条目 DTO（`wenda/comments/{id}/json`），支持嵌套回复列表 [replyComments]。
 *
 * @property anonymous 是否匿名评论：`1` 匿名，`0` 实名
 * @property publishDate 评论发布时间戳，单位毫秒
 * @property replyCommentId 直接回复的父评论 ID（一级评论通常为 `0`）
 * @property rootCommentId 所属一级根评论 ID（一级评论通常为 `0`）
 */
@Serializable
data class WendaCommentDto(
    val anonymous: Int = 0,
    val appendForContent: Int = 0,
    val articleId: Int = 0,
    val canEdit: Boolean = false,
    val content: String = "",
    val contentMd: String = "",
    val id: Int = 0,
    val niceDate: String = "",
    val publishDate: Long = 0L,
    val replyCommentId: Int = 0,
    val replyComments: List<WendaCommentDto> = emptyList(),
    val rootCommentId: Int = 0,
    val status: Int = 0,
    val toUserId: Int = 0,
    val toUserName: String = "",
    val userId: Int = 0,
    val userName: String = "",
    val zan: Int = 0,
)
