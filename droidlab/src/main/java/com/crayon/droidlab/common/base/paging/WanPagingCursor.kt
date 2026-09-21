package com.crayon.droidlab.common.base.paging

import com.crayon.droidlab.data.remote.dto.PageDto

/**
 * WanAndroid 分页页码起始约定。
 *
 * 早期接口页码从 0 开始，后期接口改为从 1 开始，官方无法统一。
 * 使用 [PageStart] 明确声明每个接口的约定，配合 [WanPagingCursor] 自动处理偏移。
 *
 * 在 [WanApi][com.crayon.droidlab.data.remote.api.WanApi] 的每个分页接口注释中
 * 已标注对应的 [PageStart] 值，可直接查阅。
 */
enum class PageStart(val value: Int) {
    /** 首页文章、广场、收藏列表、搜索、最新项目、教程文章等 — 页码从 0 开始 */
    ZERO(0),

    /** 项目列表、积分排行榜、问答、公众号、消息、分享文章等 — 页码从 1 开始 */
    ONE(1)
}

// ── PageDto 扩展 ──────────────────────────────────────────────────────

/**
 * 将响应中的 `curPage` 归一化为从 0 开始的索引，方便与请求页码对齐比较。
 *
 * - 0-based 接口：请求 page=0 → curPage=1 → normalizedPage=0
 * - 1-based 接口：请求 page=1 → curPage=1 → normalizedPage=0
 */
val <T> PageDto<T>.normalizedPage: Int
    get() = curPage - 1

// ── WanPagingCursor ───────────────────────────────────────────────────

/**
 * WanAndroid 专用分页游标，对接 [PagingListViewModel] 骨架。
 *
 * 封装了 WanAndroid API 的两个分页特性：
 * - **页码起始差异**：早期接口从 0 开始，后期接口从 1 开始，通过 [firstPage] 参数声明
 * - **响应结构适配**：使用 `PageDto.over` 字段判断是否还有更多
 *
 * 使用方式（在 ViewModel 中）：
 * ```kotlin
 * class ArticleViewModel(
 *     private val repo: ArticleRepository
 * ) : PagingListViewModel<ArticleDto>(
 *     cursor = WanPagingCursor(firstPage = PageStart.ZERO) { page ->
 *         repo.getArticles(page)
 *     }
 * )
 * ```
 *
 * @param T       列表元素类型
 * @param firstPage 首页页码约定，直接传 [PageStart] 的 value 即可
 * @param fetch   实际的网络请求函数，接收当前请求页码，返回 [PageDto]
 */
class WanPagingCursor<T>(
    private val firstPage: Int,
    private val fetch: suspend (page: Int) -> PageDto<T>
) : PagingCursor<T> {

    private var currentPage = firstPage

    /**
     * 缓存最近一次成功请求的 `over` 状态，供 [hasMore] 读取。
     *
     * 不能靠 lastPageData.size 判断：WanAndroid 某些接口（如广场）会因为
     * 过滤自见文章导致单页数据不足 pageSize，但并不代表这就是最后一页。
     * 必须使用服务端返回的 `over` 字段才能准确判断。
     */
    private var lastOver: Boolean = false

    override suspend fun loadFirstPage(): Result<List<T>> {
        currentPage = firstPage
        return runCatching {
            val page = fetch(currentPage)
            lastOver = page.over
            page.datas
        }
    }

    override suspend fun loadNextPage(currentData: List<T>): Result<List<T>> {
        val nextPage = currentPage + 1
        return runCatching {
            val page = fetch(nextPage)
            // 请求成功才推进页码，失败时保持不变，保证重试的是同一页
            currentPage = nextPage
            lastOver = page.over
            page.datas
        }
    }

    /**
     * 判断是否还有更多数据。
     *
     * 直接使用服务端返回的 `over` 字段：`over == true` 表示已是最后一页。
     * 如果最近一次请求失败（lastOver 未更新），保守返回 true 允许重试。
     */
    override fun hasMore(lastPageData: List<T>): Boolean = !lastOver
}
