package per.goweii.wanandroid.ui.viewmodel

import androidx.annotation.MainThread
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.repository.ArticleRepository

/** 由单个页面持有。在主线程登记和清理，旧会话的完成回调不能解锁新请求。 */
internal class ArticleCollectRequests(
    private val repository: ArticleRepository,
    private val onPendingChanged: (Map<Int, Boolean>) -> Unit,
) {
    private val jobs = mutableMapOf<Int, Job>()
    private var pending = emptyMap<Int, Boolean>()
    
    @MainThread
    suspend fun submit(id: Int, target: Boolean): AppResult<Unit>? {
        if (id in jobs) return null
        val job = currentCoroutineContext().job
        job.ensureActive()
        jobs[id] = job
        try {
            pending = pending + (id to target)
            onPendingChanged(pending)
            val result =
                if (target) repository.collectArticle(id) else repository.uncollectArticle(id)
            job.ensureActive()
            return result
        } finally {
            if (jobs[id] === job) {
                jobs.remove(id)
                pending = pending - id
                onPendingChanged(pending)
            }
        }
    }
    
    /** 调用方同时重置页面状态中的 collecting，避免切号时发送中间状态。 */
    @MainThread
    fun cancelAll() {
        val previous = jobs.values.toList()
        jobs.clear()
        pending = emptyMap()
        previous.forEach { it.cancel() }
    }
}
