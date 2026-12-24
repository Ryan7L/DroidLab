package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 鸿蒙专栏首页数据（`harmony/index/json`）。
 *
 * 服务端实际返回三组 [ChapterDto]（其 `articleList` 携带具体条目），并非数组。
 */
@Serializable
data class HarmonyIndexDto(
    val links: ChapterDto = ChapterDto(),
    @SerialName("open_sources") val openSources: ChapterDto = ChapterDto(),
    val tools: ChapterDto = ChapterDto(),
)
