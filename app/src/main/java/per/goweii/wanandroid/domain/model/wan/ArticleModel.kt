package per.goweii.wanandroid.domain.model.wan

/**
 * 玩安卓文章领域模型（首页、广场、问答、体系、项目、公众号及收藏列表共用）。
 */
data class ArticleModel(
    val author: String? = "",
    val chapterId: Int = 0,
    val chapterName: String? = "",
    /** 当前登录用户是否已收藏该文章。 */
    val isCollect: Boolean = false,
    /** 所属课程 ID，玩安卓主站常规文章默认为 `13`。 */
    val courseId: Int = 13,
    val desc: String? = "",
    val coverImg: String? = "",
    /** 是否为新发布文章（列表中用于展示「新」角标）。 */
    val isFresh: Boolean = false,
    val id: Int = 0,
    val url: String = "",
    /** 格式化后的发布时间文案（对应接口 `niceDate` / `niceShareDate`）。 */
    val publishDate: String? = "",
    val origin: String? = "",
    /** 真实体系父分类 ID（搜索/广场等聚合列表中可能与 [superChapterId] 不同）。 */
    val realSuperChapterId: Int = 0,
    /** 分享时间戳（毫秒，未设置时为 `0L`）。 */
    val shareDate: Long = 0L,
    val superChapterId: Int = 0,
    val superChapterName: String? = "",
    val tags: List<TagModel> = emptyList(),
    val title: String = "",
    /** 文章类型标识（如 `0` 普通文章、`1` 置顶文章）。 */
    val type: Int = 0,
    val userId: Int = 0,
    /** 是否为首页置顶文章。 */
    val isTop: Boolean = false,
    /**
     * 收藏前的原文 id（仅收藏列表条目有值；主动添加的收藏为 -1）。
     * 取消收藏 `lg/uncollect/{id}/json` 时作为 originId 参数传入。
     */
    val originId: Int = -1,
    /** 审核状态：`1` 表示已通过审核，`0` 表示审核中。 */
    val audit: Int = 1,
)

/**
 * 文章来源角标标签（如「公众号」、「项目」、「问答」）。
 *
 * @param url 标签对应的相对路径，用于拼接跳转至对应栏目列表
 */
data class TagModel(
    val name: String,
    val url: String
)
