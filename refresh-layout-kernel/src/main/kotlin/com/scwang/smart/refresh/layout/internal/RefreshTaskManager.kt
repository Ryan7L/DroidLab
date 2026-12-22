package com.scwang.smart.refresh.layout.internal

import android.animation.ValueAnimator
import android.os.Handler
import com.scwang.smart.refresh.layout.constant.RefreshState

/**
 * [com.scwang.smart.refresh.layout.SmartRefreshLayout] 的任务、轮次与动画生命周期管理器。
 *
 * 维护离窗代数与单调递增的刷新/加载业务轮次，隔离跨轮次延时回调与迟到的自定义 `autoOpen` 通知，
 * 并统一规范属性动画取消协议（`duration = 0L`）及离窗时的彻底清理。
 */
internal class RefreshTaskManager(
    private val handlerProvider: () -> Handler?,
) {

    /** 自动加载延时触发 `onLoadMore` 的当前挂起任务 */
    private var autoLoadMoreRunnable: Runnable? = null

    /** 框架默认“无监听器自动结束加载”挂起任务（与业务主动调用的 `finishLoadMore` 严格隔离） */
    private var defaultAutoFinishLoadMoreRunnable: Runnable? = null

    /** 当前默认自动结束加载任务绑定的加载业务轮次 */
    private var defaultAutoFinishLoadMoreRoundId: Long = -1L

    /** 单调递增的加载会话序号，防止上一轮残留的自动加载延时任务跨轮次误触发 */
    var loadMoreSessionId: Long = 0L
        private set

    /** 单调递增的离窗代数，在同步回调内发生 detach/重挂载后立即阻断旧逻辑 */
    var detachGeneration: Long = 0L
        private set

    /** 单调递增的刷新业务轮次，隔离跨轮次延时 `finishRefresh` 与取消操作 */
    var refreshRoundId: Long = 0L
        private set

    /** 由 `Refreshing` 切入 `RefreshFinish` 时签发的阶段 2 收尾轮次 */
    var refreshFinishStage2RoundId: Long = 0L
        private set

    /** 单调递增的加载业务轮次，隔离跨轮次延时 `finishLoadMore` 与取消操作 */
    var loadMoreRoundId: Long = 0L
        private set

    /** 由 `Loading` 切入 `LoadFinish` 时签发的阶段 2 收尾轮次 */
    var loadMoreFinishStage2RoundId: Long = 0L
        private set

    /** 已预约但尚未进入 `PullDownToRefresh` 的 `autoRefresh` 标记，防止重复递增轮次 */
    private var autoRefreshScheduled: Boolean = false

    /** 已预约但尚未进入 `PullUpToLoad` 的 `autoLoadMore` 标记，防止重复递增轮次 */
    private var autoLoadMoreScheduled: Boolean = false

    /** 当前是否持有待消费的自动刷新打开凭证（拦截离窗/取消后迟到的自定义 `autoOpen` 回调） */
    private var pendingAutoRefreshOpen: Boolean = false

    /** 当前是否持有待消费的自动加载打开凭证 */
    private var pendingAutoLoadMoreOpen: Boolean = false

    /** 是否存在尚未执行的自动加载延时触发任务 */
    val hasPendingAutoLoadMore: Boolean
        get() = autoLoadMoreRunnable != null

    /** 判断自 [generation] 以来是否发生过脱离窗口 */
    fun isDetachedSince(generation: Long): Boolean = detachGeneration != generation

    /** 判断刷新轮次 [roundId] 在挂载周期 [generation] 内是否仍有效 */
    fun isRefreshRoundValid(generation: Long, roundId: Long): Boolean =
        detachGeneration == generation && refreshRoundId == roundId

    /** 判断加载轮次 [roundId] 在挂载周期 [generation] 内是否仍有效 */
    fun isLoadMoreRoundValid(generation: Long, roundId: Long): Boolean =
        detachGeneration == generation && loadMoreRoundId == roundId

    /** 开启新一轮自动刷新预约，返回绑定的刷新轮次 */
    fun beginAutoRefresh(): Long {
        refreshRoundId++
        autoRefreshScheduled = true
        pendingAutoRefreshOpen = false
        return refreshRoundId
    }

    /** 开启新一轮自动加载预约，返回绑定的加载轮次 */
    fun beginAutoLoadMore(): Long {
        loadMoreRoundId++
        autoLoadMoreScheduled = true
        pendingAutoLoadMoreOpen = false
        return loadMoreRoundId
    }

    /** 标记自动刷新已进入打开动画阶段 */
    fun markAutoRefreshOpening() {
        autoRefreshScheduled = false
        pendingAutoRefreshOpen = true
    }

    /** 标记自动加载已进入打开动画阶段 */
    fun markAutoLoadMoreOpening() {
        autoLoadMoreScheduled = false
        pendingAutoLoadMoreOpen = true
    }

    /** 消费当前自动刷新打开凭证；已离窗、取消或重复回调时返回 `false` */
    fun consumeAutoRefreshOpen(): Boolean {
        if (!pendingAutoRefreshOpen) {
            return false
        }
        pendingAutoRefreshOpen = false
        return true
    }

    /** 消费当前自动加载打开凭证；已离窗、取消或重复回调时返回 `false` */
    fun consumeAutoLoadMoreOpen(): Boolean {
        if (!pendingAutoLoadMoreOpen) {
            return false
        }
        pendingAutoLoadMoreOpen = false
        return true
    }

    /** 作废当前刷新轮次及自动打开凭证 */
    fun invalidateRefreshRound() {
        autoRefreshScheduled = false
        pendingAutoRefreshOpen = false
        refreshRoundId++
    }

    /** 作废当前加载轮次、自动打开凭证及默认自动结束任务 */
    fun invalidateLoadMoreRound() {
        autoLoadMoreScheduled = false
        pendingAutoLoadMoreOpen = false
        cancelDefaultAutoFinishLoadMore()
        loadMoreRoundId++
    }

    /**
     * 随主状态切换同步演进加载/刷新业务轮次与打开凭证：
     * - 进出 `Loading` 时清理延时加载任务并递增 [loadMoreSessionId]；
     * - 开启新一轮头/尾周期、切入阶段 2 收尾或离开头/尾范围时推进对应业务轮次；
     * - 离开拖动打开态时立即吊销挂起的自动打开凭证。
     */
    fun onStateChanged(oldState: RefreshState, newState: RefreshState) {
        if (oldState === RefreshState.Loading || newState === RefreshState.Loading) {
            cancelPendingAutoLoadMore()
            cancelDefaultAutoFinishLoadMore()
            loadMoreSessionId++
        }

        // 刷新业务轮次维护
        if ((!oldState.isHeader || oldState === RefreshState.RefreshFinish) &&
            newState.isHeader &&
            newState !== RefreshState.RefreshFinish
        ) {
            // 吸收已由 beginAutoRefresh 递增过的 PullDownToRefresh 迁移，避免同轮次二次递增
            if (autoRefreshScheduled && newState === RefreshState.PullDownToRefresh) {
                autoRefreshScheduled = false
            } else {
                autoRefreshScheduled = false
                refreshRoundId++
            }
        } else if (oldState === RefreshState.Refreshing && newState === RefreshState.RefreshFinish) {
            // 签发阶段 2 专属轮次，隔离滞留在队列中的旧阶段 1 finishRefresh
            refreshRoundId++
            refreshFinishStage2RoundId = refreshRoundId
        } else if (oldState.isHeader && oldState !== RefreshState.RefreshFinish && !newState.isHeader) {
            refreshRoundId++
        }
        if (!(newState.isHeader && newState.isDragging)) {
            pendingAutoRefreshOpen = false
        }

        // 加载业务轮次维护
        if ((!oldState.isFooter || oldState === RefreshState.LoadFinish) &&
            newState.isFooter &&
            newState !== RefreshState.LoadFinish
        ) {
            if (autoLoadMoreScheduled && newState === RefreshState.PullUpToLoad) {
                autoLoadMoreScheduled = false
            } else {
                autoLoadMoreScheduled = false
                loadMoreRoundId++
            }
        } else if (oldState === RefreshState.Loading && newState === RefreshState.LoadFinish) {
            loadMoreRoundId++
            loadMoreFinishStage2RoundId = loadMoreRoundId
        } else if (oldState.isFooter && oldState !== RefreshState.LoadFinish && !newState.isFooter) {
            loadMoreRoundId++
        }
        if (!(newState.isFooter && newState.isDragging)) {
            pendingAutoLoadMoreOpen = false
        }
    }

    /**
     * 调度自动加载延时触发任务，绑定当前 [loadMoreSessionId]；到期前若离开加载态或离窗则丢弃。
     */
    fun scheduleAutoLoadMore(
        delayMs: Long,
        isStillLoading: () -> Boolean,
        onTrigger: () -> Unit,
    ) {
        cancelPendingAutoLoadMore()
        val expectedSessionId = loadMoreSessionId
        val runnable = object : Runnable {
            override fun run() {
                if (autoLoadMoreRunnable === this) {
                    autoLoadMoreRunnable = null
                }
                if (!isStillLoading() || loadMoreSessionId != expectedSessionId) {
                    return
                }
                onTrigger()
            }
        }
        autoLoadMoreRunnable = runnable
        handlerProvider()?.postDelayed(runnable, delayMs)
    }

    /** 取消尚未执行的自动加载延时触发任务 */
    fun cancelPendingAutoLoadMore() {
        autoLoadMoreRunnable?.let { runnable ->
            handlerProvider()?.removeCallbacks(runnable)
            autoLoadMoreRunnable = null
        }
    }

    /** 判断 [roundId] 是否已预约框架默认自动结束加载任务 */
    fun hasDefaultAutoFinishLoadMoreFor(roundId: Long): Boolean =
        defaultAutoFinishLoadMoreRunnable != null && defaultAutoFinishLoadMoreRoundId == roundId

    /**
     * 调度框架默认“无监听器自动结束加载”延时任务。
     *
     * 与业务主动调用的 `finishLoadMore(delayed)` 分离管理，确保动态绑定监听器后可精准撤销默认兜底任务。
     */
    fun scheduleDefaultAutoFinishLoadMore(
        delayMs: Long,
        roundId: Long,
        onFinish: () -> Unit,
    ) {
        cancelDefaultAutoFinishLoadMore()
        val scheduledDetachGen = detachGeneration
        val runnable = object : Runnable {
            override fun run() {
                if (defaultAutoFinishLoadMoreRunnable === this) {
                    defaultAutoFinishLoadMoreRunnable = null
                    defaultAutoFinishLoadMoreRoundId = -1L
                }
                if (!isLoadMoreRoundValid(scheduledDetachGen, roundId)) {
                    return
                }
                onFinish()
            }
        }
        defaultAutoFinishLoadMoreRunnable = runnable
        defaultAutoFinishLoadMoreRoundId = roundId
        handlerProvider()?.postDelayed(runnable, delayMs)
    }

    /** 撤销尚未执行的框架默认自动结束加载任务 */
    fun cancelDefaultAutoFinishLoadMore() {
        defaultAutoFinishLoadMoreRunnable?.let { runnable ->
            handlerProvider()?.removeCallbacks(runnable)
            defaultAutoFinishLoadMoreRunnable = null
            defaultAutoFinishLoadMoreRoundId = -1L
        }
    }

    /** [delayMs] 大于 0 时延时投递，否则同步立即执行 */
    fun postOrRun(delayMs: Long, runnable: Runnable) {
        if (delayMs > 0L) {
            postDelayed(runnable, delayMs)
        } else {
            runnable.run()
        }
    }

    /** 向宿主主线程 [Handler] 投递延时任务 */
    fun postDelayed(runnable: Runnable, delayMs: Long) {
        handlerProvider()?.postDelayed(runnable, delayMs)
    }

    /**
     * 按约定协议取消属性动画：先置 `duration = 0L` 标记取消态，再调用 [ValueAnimator.cancel]。
     *
     * @param removeListeners 离窗清理时设为 `true`，在取消前移除全部监听器
     */
    fun cancelAnimator(animator: ValueAnimator?, removeListeners: Boolean = false) {
        animator?.let {
            if (removeListeners) {
                it.removeAllListeners()
                it.removeAllUpdateListeners()
            }
            // cancel() 仍会同步回调 onAnimationEnd，监听器通过 duration == 0L 区分被取消与自然完成
            it.duration = 0L
            it.cancel()
        }
    }

    /**
     * 在 `onDetachedFromWindow` 早期递增离窗代数与全部轮次并作废打开凭证，
     * 保证离窗过程中触发的任何同步回调都能立即感知失效。
     */
    fun markDetached() {
        detachGeneration++
        cancelPendingAutoLoadMore()
        cancelDefaultAutoFinishLoadMore()
        loadMoreSessionId++
        refreshRoundId++
        loadMoreRoundId++
        autoRefreshScheduled = false
        autoLoadMoreScheduled = false
        pendingAutoRefreshOpen = false
        pendingAutoLoadMoreOpen = false
    }

    /** 清空主线程 [Handler] 队列中所有挂起回调与自动加载任务 */
    fun clearPendingCallbacks() {
        cancelPendingAutoLoadMore()
        cancelDefaultAutoFinishLoadMore()
        handlerProvider()?.removeCallbacksAndMessages(null)
    }

    /** 离窗一站式清理：推进代数作废全部轮次，并清空所有待执行回调 */
    fun clearPendingTasksOnDetach() {
        markDetached()
        clearPendingCallbacks()
    }
}
