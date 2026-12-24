package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * WanAndroid 通用分页数据结构。
 *
 * @property curPage 当前页码：0-based 请求接口返回 `requestPage + 1`，1-based 请求接口返回 `requestPage`
 * @property offset 当前页首条数据在总列表中的偏移量
 * @property over 是否已到达末页（`true` 表示无更多数据）
 */
@Serializable
data class PageDto<T>(
    val curPage: Int = 0,
    val datas: List<T> = emptyList(),
    val offset: Int = 0,
    val over: Boolean = true,
    val pageCount: Int = 0,
    val size: Int = 0,
    val total: Int = 0,
)
