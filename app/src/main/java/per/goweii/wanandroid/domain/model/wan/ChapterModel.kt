package per.goweii.wanandroid.domain.model.wan

/**
 * 章节/分类领域模型（体系树、项目分类、公众号、教程、鸿蒙专栏、最受欢迎板块共用）
 */
data class ChapterModel(
    val author: String = "",
    /** 二级子分类列表（体系树顶级节点有值，叶子节点为空列表）。 */
    val children: List<ChapterModel> = emptyList(),
    /** 课程 ID，玩安卓主站常规分类默认为 `13`。 */
    val courseId: Int = 13,
    val cover: String = "",
    val desc: String = "",
    val id: Int = 0,
    /** 开源/版权协议名称（沿用后端字段拼写，教程专栏场景有值）。 */
    val lisense: String = "",
    /** 开源/版权协议详情链接（沿用后端字段拼写）。 */
    val lisenseLink: String = "",
    val name: String = "",
    val order: Int = 0,
    /** 父分类 ID，顶级分类为 `0`。 */
    val parentChapterId: Int = 0,
    val type: Int = 0,
    /** 是否允许用户控制该分类置顶状态。 */
    val userControlSetTop: Boolean = false,
    /** 可见性标志：`1` 可见，`0` 隐藏。 */
    val visible: Int = 1
)
