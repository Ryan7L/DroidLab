package com.crayon.droidlab.common.base.paging

/**
 * 分页游标策略：把"如何请求下一页"这件事从 ViewModel 状态机中剥离出来。
 *
 * 不同分页协议（按 offset、按页码、按游标 token 等）在"下一页怎么请求、
 * 怎么判断还有没有更多"这件事上天然不同，但"是否正在加载、失败了怎么办、
 * 加载更多和刷新的互斥"这些状态机层面的逻辑是所有协议共通的。
 * 这个接口只负责前者，[PagingListViewModel] 负责后者，两者组合而非合并，
 * 这样新增一种分页协议时，只需要新增一个 PagingCursor 实现，
 * 不需要改动 PagingListViewModel 本身。
 */
interface PagingCursor<T> {
    /** 请求第一页数据 / 重新开始翻页时调用（对应"下拉刷新"里"整体替换"的取数逻辑） */
    suspend fun loadFirstPage(): Result<List<T>>

    /** 基于当前已加载的完整列表，请求下一页数据 */
    suspend fun loadNextPage(currentData: List<T>): Result<List<T>>

    /**
     * 根据"最近一次成功请求返回的这一页数据"，判断是否还有更多可以继续加载。
     * 不同协议判断依据不同（offset 模式看数据量是否够一页，页码模式看是否已到最后一页），
     * 交由具体实现决定。
     */
    fun hasMore(lastPageData: List<T>): Boolean
}

/**
 * offset 模式的游标实现：下一页请求"从已加载条数开始，再取 pageSize 条"。
 *
 * 这个模式下游标可以直接从 currentData.size 现算，不需要额外维护状态——
 * 这也是它比页码模式简单的地方：不存在"游标状态和 data 不同步"的风险。
 *
 * @param pageSize 每页数量
 * @param fetch 实际的分页查询函数，通常是对 Repository 某个方法的直接引用
 */
class OffsetPagingCursor<T>(
    private val pageSize: Int,
    private val fetch: suspend (offset: Int, count: Int) -> Result<List<T>>
) : PagingCursor<T> {

    override suspend fun loadFirstPage(): Result<List<T>> = fetch(0, pageSize)

    override suspend fun loadNextPage(currentData: List<T>): Result<List<T>> =
        fetch(currentData.size, pageSize)

    /** 如果这一页返回的数据量达到了 pageSize，大概率后面还有更多；不足一页说明已经到底了 */
    override fun hasMore(lastPageData: List<T>): Boolean = lastPageData.size >= pageSize
}

/**
 * 页码模式的分页查询结果：除了这一页的数据，还需要服务端告知总页数，
 * 用于准确判断"是否还有更多"，而不是像 offset 模式那样靠"这页数据是否够多"去猜测
 * ——页码模式下即使某一页因为服务端去重等原因返回条数不足 pageSize，
 * 也不代表这就是最后一页，所以不能复用 offset 模式的 hasMore 判断逻辑。
 */
data class PagedResult<T>(val items: List<T>, val totalPages: Int)

/**
 * 页码模式的游标实现：下一页请求"当前页码 + 1"。
 *
 * 页码必须作为独立于 data 的状态单独维护，不能从 data.size 反推
 * （data.size / pageSize 在某一页数据不满、或者请求失败重试等场景下，
 * 算出来的页码会和服务端实际记录的翻页进度产生偏差）。
 *
 * @param pageSize 每页数量
 * @param fetch 实际的分页查询函数，返回值需要包含总页数信息
 */
class PageNumberPagingCursor<T>(
    private val pageSize: Int,
    private val fetch: suspend (page: Int, pageSize: Int) -> Result<PagedResult<T>>
) : PagingCursor<T> {

    /** 当前已经成功加载到的页码；页码从 1 开始，是这个类唯一需要跨调用维护的状态 */
    private var currentPage = 1

    /** 服务端返回的总页数，用于 hasMore 判断；初始给一个足够大的值，避免首次加载前误判为"没有更多" */
    private var totalPages = Int.MAX_VALUE

    override suspend fun loadFirstPage(): Result<List<T>> {
        currentPage = 1
        return fetch(currentPage, pageSize).map { paged ->
            totalPages = paged.totalPages
            paged.items
        }
    }

    override suspend fun loadNextPage(currentData: List<T>): Result<List<T>> {
        val nextPage = currentPage + 1
        return fetch(nextPage, pageSize).map { paged ->
            // 只有请求成功后才推进 currentPage，失败时保持不变，
            // 保证重试请求的还是同一页，不会跳页/漏页
            currentPage = nextPage
            totalPages = paged.totalPages
            paged.items
        }
    }

    /** 页码模式下由服务端明确告知总页数，直接比较当前页和总页数即可，不需要猜测 */
    override fun hasMore(lastPageData: List<T>): Boolean = currentPage < totalPages
}