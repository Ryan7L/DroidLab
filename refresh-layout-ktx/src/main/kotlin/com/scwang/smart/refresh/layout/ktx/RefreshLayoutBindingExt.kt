package com.scwang.smart.refresh.layout.ktx

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.observer.RefreshObserverHandle
import com.scwang.smart.refresh.layout.observer.RefreshRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 将 [SmartRefreshLayout] 的刷新与加载更多业务请求绑定到 [lifecycleOwner] 的生命周期，
 * 并在 [onRequest] 返回 [PageResult] 后自动执行轮次安全的收尾动画与分页状态更新。
 *
 * 行为约定：
 * 1. **单所有权**：同一布局同时仅允许一个业务请求处理器，重复绑定会立即抛出 [IllegalStateException]；
 * 2. **轮次安全**：基于 [RefreshRequest] 凭证自动拦截跨轮次迟到结果、重复收尾及脱离后返回，
 *    不会误关闭新一轮刷新/加载或污染 `noMoreData`；
 * 3. **取消安全**：协程被取消（含页面销毁或视图脱离）时保持 [CancellationException] 正常传播，
 *    仅安全收起当前仍有效的轮次且不写入“没有更多数据”；
 * 4. **不重放**：页面经历 `STOPPED -> STARTED` 恢复时不会重发历史请求；
 * 5. **不越权开启功能**：绑定不会自动修改 `mEnableLoadMore`，也不会影响独立状态观察者。
 *
 * @param lifecycleOwner 绑定的生命周期宿主（Fragment 中建议传入 `viewLifecycleOwner`）
 * @param onRequest 挂起业务回调，返回 [PageResult] 描述成功/失败/取消及 `hasMore`
 * @return 可手动提前解绑的幂等句柄 [RefreshObserverHandle]
 */
fun SmartRefreshLayout.bindPageRequests(
    lifecycleOwner: LifecycleOwner,
    onRequest: suspend (request: RefreshRequest) -> PageResult,
): RefreshObserverHandle {
    val lifecycle = lifecycleOwner.lifecycle
    if (lifecycle.currentState === Lifecycle.State.DESTROYED) {
        return RefreshObserverHandle {}
    }

    var activeJob: Job? = null
    var isDisposed = false
    lateinit var lifecycleObserver: DefaultLifecycleObserver
    var requestHandle: RefreshObserverHandle? = null
    var detachHandle: RefreshObserverHandle? = null

    fun disposeBinding() {
        if (isDisposed) {
            return
        }
        isDisposed = true
        activeJob?.cancel()
        activeJob = null
        requestHandle?.dispose()
        requestHandle = null
        detachHandle?.dispose()
        detachHandle = null
        lifecycle.removeObserver(lifecycleObserver)
    }

    requestHandle = bindRequestHandler { request ->
        if (isDisposed) {
            return@bindRequestHandler
        }
        activeJob?.cancel()
        val job = lifecycleOwner.lifecycleScope.launch(Dispatchers.Main.immediate) {
            try {
                when (val result = onRequest(request)) {
                    is PageResult.Success -> request.finish(
                        success = true,
                        hasMore = result.hasMore,
                        delayed = result.delayed,
                    )

                    is PageResult.Failure -> request.finish(
                        success = false,
                        hasMore = true,
                        delayed = result.delayed,
                    )

                    PageResult.Cancelled -> request.cancel()
                }
            } catch (cancellationException: CancellationException) {
                request.cancel()
                throw cancellationException
            } catch (throwable: Throwable) {
                request.finish(success = false, hasMore = true)
                throw throwable
            }
        }
        activeJob = job
        job.invokeOnCompletion {
            if (activeJob === job) {
                activeJob = null
            }
        }
    }

    lifecycleObserver = object : DefaultLifecycleObserver {
        override fun onDestroy(owner: LifecycleOwner) {
            disposeBinding()
        }
    }

    detachHandle = addDetachObserver {
        // 视图脱离窗口时取消在途请求，保留生命周期绑定以支持临时移除后重挂载。
        activeJob?.cancel()
        activeJob = null
    }

    lifecycle.addObserver(lifecycleObserver)

    return RefreshObserverHandle { disposeBinding() }
}
