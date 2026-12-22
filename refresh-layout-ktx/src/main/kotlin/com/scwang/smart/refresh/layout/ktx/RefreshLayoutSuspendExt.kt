package com.scwang.smart.refresh.layout.ktx

import android.os.Handler
import android.os.Looper
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.ext.isFullyIdle
import com.scwang.smart.refresh.layout.observer.RefreshObserverHandle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private val mainThreadHandler: Handler by lazy(LazyThreadSafetyMode.PUBLICATION) {
    Handler(Looper.getMainLooper())
}

/** 将回调切回主线程执行，供协程取消时从任意线程安全注销观察者。 */
private inline fun runOnMainThread(crossinline action: () -> Unit) {
    if (Looper.myLooper() === Looper.getMainLooper()) {
        action()
    } else {
        mainThreadHandler.post { action() }
    }
}

/**
 * 挂起直到 [SmartRefreshLayout] 进入完全空闲态（[isFullyIdle] 为 `true`：无进行中状态、无预约任务且无运行中动画）。
 *
 * - 若当前已完全空闲则立即返回；
 * - 等待期间若视图脱离窗口，内核会将状态与动画清理归零并唤醒完成，同时注销观察者，避免永久挂起；
 * - 协程取消（即使来自后台线程）也会保证在主线程安全注销独立观察者，避免并发修改观察者列表。
 */
suspend fun SmartRefreshLayout.awaitIdle() {
    withContext(Dispatchers.Main.immediate) {
        if (isFullyIdle) {
            return@withContext
        }
        suspendCancellableCoroutine { continuation ->
            var snapshotHandle: RefreshObserverHandle? = null
            var detachHandle: RefreshObserverHandle? = null
            fun disposeObservers() {
                snapshotHandle?.dispose()
                snapshotHandle = null
                detachHandle?.dispose()
                detachHandle = null
            }

            detachHandle = addDetachObserver {
                disposeObservers()
                if (continuation.isActive) {
                    continuation.resume(Unit)
                }
            }

            snapshotHandle = addSnapshotObserver(emitImmediately = true) { snapshot ->
                if (snapshot.isFullyIdle) {
                    disposeObservers()
                    if (continuation.isActive) {
                        continuation.resume(Unit)
                    }
                }
            }

            continuation.invokeOnCancellation {
                runOnMainThread { disposeObservers() }
            }
        }
    }
}

/**
 * 挂起直到主状态切换至指定的 [targetState]。
 *
 * - 若当前已处于 [targetState] 则立即返回；
 * - 若等待非 [RefreshState.None] 状态期间视图脱离窗口，会注销监听并以 [CancellationException] 结束挂起，
 *   避免永久等待；
 * - 协程取消（即使来自后台线程）也会在主线程安全注销观察者。
 */
suspend fun SmartRefreshLayout.awaitState(targetState: RefreshState) {
    withContext(Dispatchers.Main.immediate) {
        if (getState() === targetState) {
            return@withContext
        }
        suspendCancellableCoroutine { continuation ->
            var stateHandle: RefreshObserverHandle? = null
            var detachHandle: RefreshObserverHandle? = null
            fun disposeObservers() {
                stateHandle?.dispose()
                stateHandle = null
                detachHandle?.dispose()
                detachHandle = null
            }

            detachHandle = addDetachObserver {
                disposeObservers()
                if (continuation.isActive) {
                    if (targetState === RefreshState.None) {
                        continuation.resume(Unit)
                    } else {
                        continuation.resumeWithException(
                            CancellationException("SmartRefreshLayout detached before reaching $targetState"),
                        )
                    }
                }
            }

            stateHandle = addStateObserver { _, newState ->
                if (newState === targetState) {
                    disposeObservers()
                    if (continuation.isActive) {
                        continuation.resume(Unit)
                    }
                }
            }

            continuation.invokeOnCancellation {
                runOnMainThread { disposeObservers() }
            }
        }
    }
}

/** 挂起直到进入 [RefreshState.Refreshing] 状态。 */
suspend fun SmartRefreshLayout.awaitRefresh() = awaitState(RefreshState.Refreshing)

/** 挂起直到进入 [RefreshState.Loading] 状态。 */
suspend fun SmartRefreshLayout.awaitLoadMore() = awaitState(RefreshState.Loading)
