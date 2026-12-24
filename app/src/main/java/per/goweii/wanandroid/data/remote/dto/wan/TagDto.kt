package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 文章标签数据传输对象（如“公众号”、“项目”、“问答”角标）。
 *
 * @property url 标签关联的站内相对路径（如 `/wxarticle/list/408/1`），可能为空字符串
 */
@Serializable
data class TagDto(
    val name: String = "",
    val url: String = "",
)
