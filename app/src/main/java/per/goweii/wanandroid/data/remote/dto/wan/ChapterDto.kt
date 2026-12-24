package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 章节 / 分类通用数据传输对象。
 *
 * 被以下接口复用：
 * - 体系数据 `tree/json`
 * - 项目分类 `project/tree/json`
 * - 公众号列表 `wxarticle/chapters/json`
 * - 教程列表 `chapter/547/sublist/json`
 * - 鸿蒙专栏子项 `harmony/index/json`（携带非空 [articleList]）
 * - 最受欢迎路线 `popular/route/json`
 *
 * @property courseId 课程归属 ID，主站默认值为 `13`
 * @property lisense 教程开源协议名称（保留服务端原始拼写）
 * @property order 同级排序权重，数值越小越靠前
 * @property parentChapterId 父级分类 ID，一级分类通常为 `0`
 * @property visible 可见性标识：`1` 可见，`0` 隐藏
 */
@Serializable
data class ChapterDto(
    val articleList: List<ArticleDto> = emptyList(),
    val author: String = "",
    val children: List<ChapterDto> = emptyList(),
    val courseId: Int = 13,
    val cover: String = "",
    val desc: String = "",
    val id: Int = 0,
    val lisense: String = "",
    val lisenseLink: String = "",
    val name: String = "",
    val order: Int = 0,
    val parentChapterId: Int = 0,
    val type: Int = 0,
    val userControlSetTop: Boolean = false,
    val visible: Int = 1,
)
