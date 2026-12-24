package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 文章 / 项目 / 问答通用数据传输对象。
 *
 * 被以下接口复用：
 * - 首页文章列表 `article/list/{page}/json`
 * - 置顶文章 `article/top/json`
 * - 知识体系下的文章 `article/list/{page}/json?cid={cid}`
 * - 导航文章 `navi/json`（注意：`navi/json` 中 `shareDate` 会返回 `null`）
 * - 项目列表 `project/list/{page}/json?cid={cid}`
 * - 最新项目 `article/listproject/{page}/json`
 * - 搜索结果 `article/query/{page}/json`
 * - 问答列表 `wenda/list/{page}/json`
 * - 最受欢迎问答 `popular/wenda/json`
 * - 广场列表 `user_article/list/{page}/json`
 * - 公众号文章 `wxarticle/list/{id}/{page}/json`
 * - 鸿蒙专栏条目 `harmony/index/json`
 *
 * 非直观字段约定：
 * - [audit] 审核状态，`1` 表示审核通过；
 * - [courseId] 课程归属 ID，主站默认值为 `13`；
 * - [envelopePic] 封面图 URL，项目类条目非空，普通文章多为空字符串；
 * - [publishTime] / [shareDate] 均为毫秒时间戳（`navi/json` 中 [shareDate] 为 `null`）；
 * - [realSuperChapterId] 服务端真实一级分类 ID，常用于跳转体系/导航；
 * - [type] 文章类型标识（如 `0` 普通文章，`1` 常见于置顶接口返回项）；
 * - [userId] 分享人 ID，非用户分享条目通常为 `-1`；
 * - [visible] 可见性标识，`1` 可见、`0` 隐藏。
 */
@Serializable
data class ArticleDto(
    val adminAdd: Boolean = false,
    val apkLink: String? = "",
    val audit: Int = 1,
    val author: String? = "",
    val canEdit: Boolean = false,
    val chapterId: Int = 0,
    val chapterName: String? = "",
    val collect: Boolean = false,
    val courseId: Int = 13,
    val desc: String? = "",
    @SerialName("descMd") val descMd: String? = "",
    val envelopePic: String? = "",
    val fresh: Boolean = false,
    val host: String? = "",
    val id: Int = 0,
    val isAdminAdd: Boolean = false,
    val link: String = "",
    val niceDate: String? = "",
    val niceShareDate: String? = "",
    val origin: String? = "",
    val prefix: String? = "",
    val projectLink: String? = "",
    val publishTime: Long = 0L,
    val realSuperChapterId: Int = 0,
    val selfVisible: Int = 0,
    val shareDate: Long? = null,
    val shareUser: String? = "",
    val superChapterId: Int = 0,
    val superChapterName: String? = "",
    val tags: List<TagDto> = emptyList(),
    val title: String = "",
    val type: Int = 0,
    val userId: Int = 0,
    val visible: Int = 1,
    val zan: Int = 0,
) {
    /** 优先展示原作者，其次分享人。 */
    val displayAuthor: String
        get() = author?.takeIf { it.isNotBlank() }
            ?: shareUser?.takeIf { it.isNotBlank() }
            ?: ""
}
