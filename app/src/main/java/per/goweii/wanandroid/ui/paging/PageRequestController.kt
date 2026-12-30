package per.goweii.wanandroid.ui.paging

import kotlinx.coroutines.job
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import per.goweii.wanandroid.core.result.AppResult

/**
 * 轻量分页请求控制器（按页面独享实例）：
 * - 拒绝重复刷新或并发追加请求；
 * - 下拉刷新优先并自动取消进行中的加载更多；
 * - 仅允许当前活跃任务提交结果、推进下一页游标并清理加载标记；
 * - 刷新失败时保留原游标，避免后续上拉页码错乱。
 */
class PageRequestController(
    private val firstPage: Int,
) {
    private var nextPage: Int = firstPage
    private var activeJob: Job? = null
    private var isLoadingMoreActive: Boolean = false

    val isLoading: Boolean
        get() = activeJob != null

    val currentNextPage: Int
        get() = nextPage

    /** 取消进行中的分页请求；[resetCursor] 为 `true` 时同时将游标重置回 [firstPage]。 */
    fun cancel(resetCursor: Boolean = false) {
        activeJob?.cancel()
        activeJob = null
        isLoadingMoreActive = false
        if (resetCursor) {
            nextPage = firstPage
        }
    }

    /**
     * 执行一次下拉刷新（`append = false`）或上拉追加（`append = true`）。
     */
    suspend fun <T> execute(
        append: Boolean,
        canAppend: () -> Boolean,
        onStart: (append: Boolean) -> Unit = {},
        fetch: suspend (page: Int) -> AppResult<T>,
        shouldCommit: () -> Boolean = { true },
        nextPageOf: (T) -> Int,
        hasMoreOf: (T) -> Boolean,
        onSuccess: (data: T, append: Boolean) -> Unit,
        onError: (error: AppResult.Error) -> Unit,
        onFinish: (wasActive: Boolean) -> Unit = {},
    ): PageResult = coroutineScope {
        if (append) {
            if (activeJob != null || !canAppend()) {
                return@coroutineScope PageResult.Cancelled
            }
        } else if (activeJob != null) {
            if (isLoadingMoreActive) {
                activeJob?.cancel()
                activeJob = null
                isLoadingMoreActive = false
            } else {
                return@coroutineScope PageResult.Cancelled
            }
        }

        val currentJob = coroutineContext.job
        val requestPage = if (append) nextPage else firstPage
        activeJob = currentJob
        isLoadingMoreActive = append
        onStart(append)

        try {
            val result = fetch(requestPage)
            ensureActive()
            if (activeJob !== currentJob || !shouldCommit()) {
                return@coroutineScope PageResult.Cancelled
            }
            when (result) {
                is AppResult.Success -> {
                    val data = result.data
                    nextPage = nextPageOf(data)
                    val hasMore = hasMoreOf(data)
                    onSuccess(data, append)
                    PageResult.Success(hasMore = hasMore)
                }

                is AppResult.Error -> {
                    onError(result)
                    PageResult.Failure(result.throwable)
                }
            }
        } finally {
            if (activeJob === currentJob) {
                activeJob = null
                isLoadingMoreActive = false
                onFinish(currentJob.isActive)
            }
        }
    }
}
