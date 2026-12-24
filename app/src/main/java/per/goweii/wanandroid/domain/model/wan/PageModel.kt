package per.goweii.wanandroid.domain.model.wan

/**
 * 玩安卓通用分页领域模型，对应接口标准分页结构。
 */
data class PageModel<T>(
    /** 服务端返回的当前页序号（玩安卓部分 0-based 分页接口在响应中返回 1-based 计数）。 */
    val curPage: Int,
    /** 当前页数据列表。 */
    val data: List<T>,
    /** 当前页首条记录在全量结果中的偏移量。 */
    val offset: Int,
    /** 是否已到达末页（`true` 表示无更多数据可加载）。 */
    val over: Boolean,
    /** 总页数。 */
    val pageCount: Int,
    /** 单页容量。 */
    val size: Int,
    /** 总记录条数。 */
    val total: Int
)
