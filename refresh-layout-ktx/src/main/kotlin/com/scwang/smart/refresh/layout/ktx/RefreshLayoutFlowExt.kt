package com.scwang.smart.refresh.layout.ktx

import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.observer.RefreshRequest
import com.scwang.smart.refresh.layout.observer.RefreshSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * 以冷流形式观察 [SmartRefreshLayout] 的只读状态快照 [RefreshSnapshot]。
 *
 * 特性：
 * - 在主线程注册与注销独立快照观察者，与 `setOnMultiListener` 互不干扰，不改变 2s/3s 自动结束与加载开关；
 * - 订阅时立即收到当前最新快照，后续自动去重，并通过 `conflate()` 保证慢收集者始终拿到最新快照；
 * - 取消收集时仅注销本次订阅，不影响其他并发订阅者。
 */
fun SmartRefreshLayout.snapshots(): Flow<RefreshSnapshot> = callbackFlow {
    val handle = addSnapshotObserver(emitImmediately = true) { snapshot ->
        trySend(snapshot)
    }
    awaitClose { handle.dispose() }
}
    .conflate()
    .flowOn(Dispatchers.Main.immediate)

/**
 * 以冷流形式观察主状态 [RefreshState] 变化（订阅即发出当前状态并自动去重）。
 */
fun SmartRefreshLayout.stateFlow(): Flow<RefreshState> =
    snapshots()
        .map { it.state }
        .distinctUntilChanged()

/**
 * 以单所有权事件流接收来自真实业务分发点的双向刷新与加载请求 [RefreshRequest]。
 *
 * 行为与取消约定：
 * - **不重放**：配合 `repeatOnLifecycle(STARTED)` 恢复收集时不会重发历史请求；
 * - **仅动画模式**：`autoRefreshAnimationOnly()` / `autoLoadMoreAnimationOnly()` 不会产生请求，
 *   由发起仅动画的调用方自行调用 `finishRefresh` / `finishLoadMore` / `closeHeaderOrFooter` 收尾；
 * - **自动加载**：仅在回弹延时到期后真正触发业务时发出一次；若在延时派发前取消收集且无其他监听器，
 *   内核会为该轮自动恢复默认收尾，避免停留在 `Loading`；
 * - **已交付请求的收尾责任**：请求一旦成功交付给收集者（例如 `val req = requests().first()`），
 *   取消 Flow 收集不会自动关闭该请求，由持有 [RefreshRequest] 的调用方负责调用 `request.finish(...)`
 *   或在协程取消分支调用 `request.cancel()`；如需自动联动生命周期与取消收尾，优先使用 [bindPageRequests]；
 * - **单所有权约束**：同一方向仅允许一个活跃处理器，重复收集会显式抛出 [IllegalStateException]。
 */
fun SmartRefreshLayout.requests(): Flow<RefreshRequest> =
    directionalRequests(handleRefresh = true, handleLoadMore = true)

/**
 * 仅接收下拉刷新业务请求的单方向流。
 *
 * 仅接管刷新方向：未订阅的加载方向保持原有行为（保留传统监听器或默认 2 秒自动结束），
 * 且可与 [loadMoreRequests] 独立共存而不冲突；同一刷新方向重复订阅仍会抛出 [IllegalStateException]。
 * 取消与收尾责任约定同 [requests]。
 */
fun SmartRefreshLayout.refreshRequests(): Flow<RefreshRequest> =
    directionalRequests(handleRefresh = true, handleLoadMore = false)

/**
 * 仅接收上拉加载更多业务请求的单方向流。
 *
 * 仅接管加载方向：未订阅的刷新方向保持原有行为（保留传统监听器或默认 3 秒自动结束），
 * 且可与 [refreshRequests] 独立共存而不冲突；同一加载方向重复订阅仍会抛出 [IllegalStateException]。
 * 取消与收尾责任约定同 [requests]。
 */
fun SmartRefreshLayout.loadMoreRequests(): Flow<RefreshRequest> =
    directionalRequests(handleRefresh = false, handleLoadMore = true)

private fun SmartRefreshLayout.directionalRequests(
    handleRefresh: Boolean,
    handleLoadMore: Boolean,
): Flow<RefreshRequest> = callbackFlow {
    val handle = bindRequestHandler(
        handleRefresh = handleRefresh,
        handleLoadMore = handleLoadMore,
    ) { request ->
        // 通道已关闭或发送失败时安全收尾本轮，避免请求无人处理导致永久停留在 Refreshing/Loading
        if (trySend(request).isFailure) {
            request.cancel()
        }
    }
    awaitClose { handle.dispose() }
}.flowOn(Dispatchers.Main.immediate)
