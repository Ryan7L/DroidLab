package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 最受欢迎 - 专栏条目 DTO（`popular/column/json`）。
 *
 * 实测响应字段与 [ChapterDto] 不同，独立建模：
 * ```json
 * {
 *   "chapterId": 0,
 *   "chapterName": "",
 *   "columnId": 2,
 *   "id": 26,
 *   "name": "Kotlin",
 *   "subChapterId": 231,
 *   "subChapterName": "",
 *   "url": "",
 *   "userId": 4943
 * }
 * ```
 *
 * @property subChapterId 对应二级分类 ID，可用于按分类拉取该专栏下的文章列表
 */
@Serializable
data class PopularColumnDto(
    val chapterId: Int = 0,
    val chapterName: String = "",
    val columnId: Int = 0,
    val id: Int = 0,
    val name: String = "",
    val subChapterId: Int = 0,
    val subChapterName: String = "",
    val url: String = "",
    val userId: Int = 0,
)
