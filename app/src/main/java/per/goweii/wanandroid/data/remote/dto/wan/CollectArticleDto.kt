package per.goweii.wanandroid.data.remote.dto.wan

import per.goweii.wanandroid.data.remote.ApiHosts
import kotlinx.serialization.Serializable

/**
 * 收藏文章列表条目 DTO（`lg/collect/list/{page}/json`、`lg/collect/add/json` 专用）。
 *
 * 注意：
 * - `id` 是**收藏记录 id**（取消收藏 `lg/uncollect/{id}/json` 使用该值），并非原文章 id；
 * - `originId` 为原文章 id；站外主动添加的收藏无原文，`originId` 为 `-1`；
 * - `publishTime` 为毫秒时间戳；
 * - 收藏列表中的部分站内博客 `link` 可能返回相对路径（如 `/blog/show/3958`），可通过 [resolvedLink] 获取完整 URL。
 */
@Serializable
data class CollectArticleDto(
    val author: String? = "",
    val chapterId: Int = 0,
    val chapterName: String? = "",
    val courseId: Int = 13,
    val desc: String? = "",
    val envelopePic: String? = "",
    val id: Int = 0,
    val link: String = "",
    val niceDate: String? = "",
    val origin: String? = "",
    val originId: Int = -1,
    val publishTime: Long = 0L,
    val title: String = "",
    val userId: Int = 0,
    val visible: Int = 0,
    val zan: Int = 0,
) {
    /** 将可能为站内相对路径的 [link]（如 `/blog/show/3958`）补全为完整 HTTPS URL。 */
    val resolvedLink: String
        get() = when {
            link.startsWith("http://") || link.startsWith("https://") -> link
            link.startsWith("/") -> ApiHosts.WAN_ANDROID_BASE_URL.trimEnd('/') + link
            else -> link
        }
}
