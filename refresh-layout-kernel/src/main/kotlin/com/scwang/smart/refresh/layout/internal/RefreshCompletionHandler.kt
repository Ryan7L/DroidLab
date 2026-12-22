package com.scwang.smart.refresh.layout.internal

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.animation.ValueAnimator.AnimatorUpdateListener
import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.MotionEvent.obtain
import android.view.animation.Interpolator
import com.scwang.smart.refresh.layout.api.RefreshComponent
import com.scwang.smart.refresh.layout.api.RefreshContent
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshKernel
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.api.ScopedAutoOpenComponent
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.listener.OnMultiListener
import com.scwang.smart.refresh.layout.util.SmartUtil
import java.lang.System.currentTimeMillis
import kotlin.math.max

/**
 * [com.scwang.smart.refresh.layout.SmartRefreshLayout] 的收尾与自动触发协调器。
 *
 * 统一编排 `finishRefresh` / `finishLoadMore` 的两阶段延时收尾与手势无缝交接、
 * `closeHeaderOrFooter` 关闭分流，以及 `autoRefresh` / `autoLoadMore` 自动拉出动画。
 * 所有延时任务均经 [RefreshTaskManager] 派发并绑定轮次/离窗代数，确保离窗或取消后不再误触发。
 */
@SuppressLint("RestrictedApi")
internal class RefreshCompletionHandler(
    private val host: Host,
    private val taskManager: RefreshTaskManager,
    private val animator: RefreshAnimator,
) {

    /** 收尾与自动触发协调器访问宿主状态与行为的窄接口 */
    internal interface Host {
        val refreshLayout: RefreshLayout
        val measuredWidth: Int
        val state: RefreshState
        var viceState: RefreshState
        val spinner: Int
        val headerHeight: Int
        val footerHeight: Int
        val headerTriggerRate: Float
        val footerTriggerRate: Float
        val reboundDuration: Int
        val reboundInterpolator: Interpolator?
        val touchSlop: Int
        var touchY: Float
        var touchSpinner: Int
        var lastTouchX: Float
        val lastTouchY: Float
        var isBeingDragged: Boolean
        var nestedInProgress: Boolean
        var totalUnconsumed: Int
        var footerLocked: Boolean
        val enableRefresh: Boolean
        val enableLoadMore: Boolean
        val enableScrollContentWhenRefreshed: Boolean
        val enableScrollContentWhenLoaded: Boolean
        val enableFooterTranslationContent: Boolean
        val enableFooterFollowWhenNoMoreData: Boolean
        val footerNoMoreData: Boolean
        val refreshHeader: RefreshComponent?
        val refreshFooter: RefreshComponent?
        val refreshContent: RefreshContent?
        val multiListener: OnMultiListener?
        val kernel: RefreshKernel
        var reboundAnimator: ValueAnimator?

        fun isEnableRefreshOrLoadMore(enable: Boolean): Boolean
        fun notifyStateChanged(state: RefreshState)
        fun updateViceState(state: RefreshState)
        fun setNoMoreData(noMoreData: Boolean)
        fun animSpinner(endSpinner: Int, startDelay: Int, interpolator: Interpolator, duration: Int): ValueAnimator?
        fun superDispatchTouchEvent(e: MotionEvent): Boolean
        fun finishRefresh()
        fun finishLoadMore()
    }

    /**
     * 两阶段结束刷新：
     * - 阶段 0：处理待执行/打开中的 `autoRefresh` 取消，或在 `Refreshing` 时立即切入 `RefreshFinish` 并预约阶段 1；
     * - 阶段 1：回调 Header `onFinish`、按需交接仍在按住的手势并延时回弹归零。
     */
    fun finishRefreshInternal(
        delay: Int,
        more: Int,
        success: Boolean,
        noMoreData: Boolean?,
    ) {
        val scheduledDetachGen = taskManager.detachGeneration
        val runnable = object : Runnable {
            var stage: Int = 0
            var expectedRoundId: Long = taskManager.refreshRoundId

            override fun run() {
                if (!taskManager.isRefreshRoundValid(scheduledDetachGen, expectedRoundId)) {
                    return
                }
                if (stage == 0) {
                    val state = host.state
                    if (state === RefreshState.None && host.viceState === RefreshState.Refreshing) {
                        // autoRefresh 尚未真正拉出，清除副状态并作废本轮
                        host.viceState = RefreshState.None
                        taskManager.invalidateRefreshRound()
                    } else if (host.reboundAnimator != null &&
                        state.isHeader &&
                        (state.isDragging || state === RefreshState.RefreshReleased)
                    ) {
                        // autoRefresh 或释放打开动画执行中，立即取消并回弹关闭
                        animator.cancelReboundAnimator()
                        taskManager.invalidateRefreshRound()
                        if (host.kernel.animSpinner(0) == null) {
                            host.notifyStateChanged(RefreshState.None)
                        } else {
                            host.notifyStateChanged(RefreshState.PullDownCanceled)
                        }
                    } else if (state === RefreshState.Refreshing) {
                        stage++
                        taskManager.postDelayed(this, more.toLong())
                        // 先切至 RefreshFinish 防止外部在延时期间仍误判为 Refreshing，并换绑阶段 2 轮次
                        host.notifyStateChanged(RefreshState.RefreshFinish)
                        if (taskManager.isDetachedSince(scheduledDetachGen)) {
                            return
                        }
                        expectedRoundId = taskManager.refreshFinishStage2RoundId
                        // 仅在真正完成一次刷新时清除 noMoreData，避免非刷新态误重置底部状态
                        if (noMoreData == false) {
                            host.setNoMoreData(false)
                        }
                    }
                    if (taskManager.isDetachedSince(scheduledDetachGen)) {
                        return
                    }
                    if (noMoreData == true) {
                        host.setNoMoreData(true)
                    }
                } else {
                    // 阶段 1：通知 Header 完成并获取收起前的停留时长
                    var reboundDelayMs = 0
                    val header = host.refreshHeader
                    if (header != null) {
                        reboundDelayMs = header.onFinish(host.refreshLayout, success)
                        if (!taskManager.isRefreshRoundValid(scheduledDetachGen, expectedRoundId)) {
                            return
                        }
                        val multiListener = host.multiListener
                        if (multiListener != null && header is RefreshHeader) {
                            multiListener.onHeaderFinish(header, success)
                            if (!taskManager.isRefreshRoundValid(scheduledDetachGen, expectedRoundId)) {
                                return
                            }
                        }
                    }
                    // 组件返回 Int.MAX_VALUE 表示暂不自动收起（如二楼或自定义常驻展示）
                    if (reboundDelayMs < Int.MAX_VALUE) {
                        if (host.isBeingDragged || host.nestedInProgress) {
                            handoffActiveTouchGesture(
                                spinnerOffsetY = host.spinner,
                                newTouchSpinner = 0,
                                downSlopOffset = -host.touchSlop * 2,
                            )
                            if (!taskManager.isRefreshRoundValid(scheduledDetachGen, expectedRoundId)) {
                                return
                            }
                        }
                        val currentSpinner = host.spinner
                        when {
                            currentSpinner > 0 -> {
                                var updateListener: AnimatorUpdateListener? = null
                                val reboundAnimator = host.animSpinner(
                                    0,
                                    reboundDelayMs,
                                    host.reboundInterpolator!!,
                                    host.reboundDuration,
                                )
                                if (host.enableScrollContentWhenRefreshed) {
                                    updateListener = host.refreshContent?.scrollContentWhenFinished(currentSpinner)
                                }
                                if (reboundAnimator != null && updateListener != null) {
                                    reboundAnimator.addUpdateListener(updateListener)
                                }
                            }

                            currentSpinner < 0 -> {
                                host.animSpinner(
                                    0,
                                    reboundDelayMs,
                                    host.reboundInterpolator!!,
                                    host.reboundDuration,
                                )
                            }

                            else -> {
                                host.kernel.moveSpinner(0, false)
                                host.kernel.setState(RefreshState.None)
                            }
                        }
                    }
                }
            }
        }
        taskManager.postOrRun(delay.toLong(), runnable)
    }

    /**
     * 两阶段结束加载更多：
     * - 阶段 0：处理待执行/打开中的 `autoLoadMore` 取消，或在 `Loading` 时立即切入 `LoadFinish` 并预约阶段 1；
     * - 阶段 1：回调 Footer `onFinish`、按 `noMoreData` 与跟随策略计算保留偏移，再滚动内容并回弹收起。
     */
    fun finishLoadMoreInternal(
        delay: Int,
        more: Int,
        success: Boolean,
        noMoreData: Boolean,
    ) {
        val scheduledDetachGen = taskManager.detachGeneration
        val runnable = object : Runnable {
            var stage: Int = 0
            var expectedRoundId: Long = taskManager.loadMoreRoundId

            override fun run() {
                if (!taskManager.isLoadMoreRoundValid(scheduledDetachGen, expectedRoundId)) {
                    return
                }
                if (stage == 0) {
                    val state = host.state
                    if (state === RefreshState.None && host.viceState === RefreshState.Loading) {
                        // autoLoadMore 尚未真正拉出，清除副状态并作废本轮
                        host.viceState = RefreshState.None
                        taskManager.invalidateLoadMoreRound()
                    } else if (host.reboundAnimator != null &&
                        (state.isDragging || state === RefreshState.LoadReleased) &&
                        state.isFooter
                    ) {
                        // autoLoadMore 或释放打开动画执行中，立即取消并回弹关闭
                        animator.cancelReboundAnimator()
                        taskManager.invalidateLoadMoreRound()
                        if (host.kernel.animSpinner(0) == null) {
                            host.notifyStateChanged(RefreshState.None)
                        } else {
                            host.notifyStateChanged(RefreshState.PullUpCanceled)
                        }
                    } else if (state === RefreshState.Loading &&
                        host.refreshFooter != null &&
                        host.refreshContent != null
                    ) {
                        stage++
                        taskManager.postDelayed(this, more.toLong())
                        host.notifyStateChanged(RefreshState.LoadFinish)
                        if (!taskManager.isDetachedSince(scheduledDetachGen)) {
                            expectedRoundId = taskManager.loadMoreFinishStage2RoundId
                        }
                        return
                    }
                    if (taskManager.isDetachedSince(scheduledDetachGen)) {
                        return
                    }
                    if (noMoreData) {
                        host.setNoMoreData(true)
                    }
                } else {
                    // 阶段 1：通知 Footer 完成并获取收起前的停留时长
                    val footer = host.refreshFooter
                    val reboundDelayMs = if (footer != null) {
                        val finishDelayMs = footer.onFinish(host.refreshLayout, success)
                        if (!taskManager.isLoadMoreRoundValid(scheduledDetachGen, expectedRoundId)) {
                            return
                        }
                        val multiListener = host.multiListener
                        if (multiListener != null && footer is RefreshFooter) {
                            multiListener.onFooterFinish(footer, success)
                            if (!taskManager.isLoadMoreRoundValid(scheduledDetachGen, expectedRoundId)) {
                                return
                            }
                        }
                        finishDelayMs
                    } else {
                        0
                    }
                    if (reboundDelayMs < Int.MAX_VALUE) {
                        val currentSpinner = host.spinner
                        // 启用无更多数据跟随且列表仍可上拉时，收起最多保留至 -footerHeight 而非完全归零
                        val needHoldFooter = noMoreData &&
                            host.enableFooterFollowWhenNoMoreData &&
                            currentSpinner < 0 &&
                            host.refreshContent?.canLoadMore() == true
                        if (!taskManager.isLoadMoreRoundValid(scheduledDetachGen, expectedRoundId)) {
                            return
                        }
                        val collapseOffset = currentSpinner - if (needHoldFooter) max(currentSpinner, -host.footerHeight) else 0
                        if (host.isBeingDragged || host.nestedInProgress) {
                            val contentCollapseOffsetY = if (host.enableFooterTranslationContent) collapseOffset else 0
                            handoffActiveTouchGesture(
                                spinnerOffsetY = contentCollapseOffsetY,
                                newTouchSpinner = currentSpinner - collapseOffset,
                                downSlopOffset = host.touchSlop * 2,
                            )
                            if (!taskManager.isLoadMoreRoundValid(scheduledDetachGen, expectedRoundId)) {
                                return
                            }
                        }
                        val stage2RoundId = expectedRoundId
                        taskManager.postDelayed(
                            {
                                if (!taskManager.isLoadMoreRoundValid(scheduledDetachGen, stage2RoundId)) {
                                    return@postDelayed
                                }
                                var updateListener: AnimatorUpdateListener? = null
                                if (host.enableScrollContentWhenLoaded && collapseOffset < 0) {
                                    updateListener = host.refreshContent?.scrollContentWhenFinished(host.spinner)
                                    // 立即向上滚动内容以顺滑露出新加载项
                                    updateListener?.onAnimationUpdate(ValueAnimator.ofInt(0, 0))
                                }
                                var closeAnimator: ValueAnimator? = null
                                val listenerAdapter = object : AnimatorListenerAdapter() {
                                    override fun onAnimationEnd(animation: Animator) {
                                        complete(animation)
                                    }

                                    fun complete(animation: Animator?) {
                                        if ((animation != null && animation.duration == 0L) ||
                                            !taskManager.isLoadMoreRoundValid(scheduledDetachGen, stage2RoundId)
                                        ) {
                                            return
                                        }
                                        host.footerLocked = false
                                        if (noMoreData) {
                                            host.setNoMoreData(true)
                                        }
                                        if (host.state === RefreshState.LoadFinish) {
                                            host.notifyStateChanged(RefreshState.None)
                                        }
                                    }
                                }
                                val latestSpinner = host.spinner
                                when {
                                    latestSpinner > 0 -> {
                                        // 当前实际露出的是 Header，直接回弹归零
                                        closeAnimator = host.kernel.animSpinner(0)
                                    }

                                    updateListener != null || latestSpinner == 0 -> {
                                        // 已通过内容滚动抵消偏移或本身归零，直接归位状态
                                        if (host.reboundAnimator != null) {
                                            animator.cancelReboundAnimator()
                                        }
                                        host.kernel.moveSpinner(0, false)
                                        host.kernel.setState(RefreshState.None)
                                    }

                                    noMoreData && host.enableFooterFollowWhenNoMoreData -> {
                                        if (latestSpinner >= -host.footerHeight) {
                                            // Footer 已处于完整高度以内，保持停留并恢复 None
                                            host.notifyStateChanged(RefreshState.None)
                                        } else {
                                            // 超拉部分动画回弹至 -footerHeight
                                            closeAnimator = host.kernel.animSpinner(-host.footerHeight)
                                        }
                                    }

                                    else -> {
                                        closeAnimator = host.kernel.animSpinner(0)
                                    }
                                }
                                if (!taskManager.isLoadMoreRoundValid(scheduledDetachGen, stage2RoundId)) {
                                    return@postDelayed
                                }
                                if (closeAnimator != null) {
                                    closeAnimator.addListener(listenerAdapter)
                                } else {
                                    listenerAdapter.complete(null)
                                }
                            },
                            (if (currentSpinner < 0) reboundDelayMs else 0).toLong(),
                        )
                    }
                }
            }
        }
        taskManager.postOrRun(delay.toLong(), runnable)
    }

    /** 关闭当前打开、拖动中或待执行的 Header/Footer */
    fun closeHeaderOrFooter() {
        val state = host.state
        if (state === RefreshState.None &&
            (host.viceState === RefreshState.Refreshing || host.viceState === RefreshState.Loading)
        ) {
            // 取消已预约但尚未启动的 autoRefresh / autoLoadMore
            val wasRefreshing = host.viceState === RefreshState.Refreshing
            host.viceState = RefreshState.None
            if (wasRefreshing) {
                taskManager.invalidateRefreshRound()
            } else {
                taskManager.invalidateLoadMoreRound()
            }
        }
        when (state) {
            RefreshState.Refreshing -> host.finishRefresh()
            RefreshState.Loading -> host.finishLoadMore()
            else -> {
                if (host.kernel.animSpinner(0) == null) {
                    host.notifyStateChanged(RefreshState.None)
                } else {
                    host.notifyStateChanged(
                        if (state.isHeader) RefreshState.PullDownCanceled else RefreshState.PullUpCanceled,
                    )
                }
            }
        }
    }

    /** 预约并执行自动刷新拉出动画（优先委托 [ScopedAutoOpenComponent]，否则回退旧版 `autoOpen` 或内置属性动画） */
    fun autoRefresh(
        delayed: Int,
        duration: Int,
        dragRate: Float,
        animationOnly: Boolean,
    ): Boolean {
        if (host.state === RefreshState.None && host.isEnableRefreshOrLoadMore(host.enableRefresh)) {
            val scheduledDetachGen = taskManager.detachGeneration
            val scheduledRoundId = taskManager.beginAutoRefresh()
            val runnable = Runnable {
                if (!taskManager.isRefreshRoundValid(scheduledDetachGen, scheduledRoundId) ||
                    host.viceState !== RefreshState.Refreshing
                ) {
                    return@Runnable
                }
                if (host.reboundAnimator != null) {
                    animator.cancelReboundAnimator()
                }

                host.lastTouchX = host.measuredWidth / 2f
                host.kernel.setState(RefreshState.PullDownToRefresh)
                if (!taskManager.isRefreshRoundValid(scheduledDetachGen, scheduledRoundId)) {
                    return@Runnable
                }

                // 签发本轮自动打开凭证，用于过滤离窗或取消后迟到的自定义 autoOpen 回调
                taskManager.markAutoRefreshOpening()

                val header = host.refreshHeader
                if (header is ScopedAutoOpenComponent) {
                    var callbackConsumed = false
                    val handled = header.autoOpen(duration, dragRate, animationOnly) {
                        if (callbackConsumed || !taskManager.isRefreshRoundValid(scheduledDetachGen, scheduledRoundId)) {
                            return@autoOpen
                        }
                        callbackConsumed = true
                        host.kernel.onAutoRefreshAnimationEnd(null, animationOnly)
                    }
                    if (handled || !taskManager.isRefreshRoundValid(scheduledDetachGen, scheduledRoundId)) {
                        return@Runnable
                    }
                }
                if (header?.autoOpen(duration, dragRate, animationOnly) == true ||
                    !taskManager.isRefreshRoundValid(scheduledDetachGen, scheduledRoundId)
                ) {
                    return@Runnable
                }

                val baseHeight = if (host.headerHeight == 0) host.headerTriggerRate else host.headerHeight.toFloat()
                val targetDragHeight = if (dragRate < 10) baseHeight * dragRate else dragRate
                val openAnimator = ValueAnimator.ofInt(host.spinner, targetDragHeight.toInt()).apply {
                    this.duration = duration.toLong()
                    interpolator = SmartUtil(SmartUtil.INTERPOLATOR_VISCOUS_FLUID)
                    addUpdateListener { animation ->
                        if (host.reboundAnimator != null) {
                            host.kernel.moveSpinner(animation.animatedValue as Int, true)
                        }
                    }
                    addListener(
                        object : AnimatorListenerAdapter() {
                            override fun onAnimationEnd(animation: Animator) {
                                if (!taskManager.isRefreshRoundValid(scheduledDetachGen, scheduledRoundId)) {
                                    return
                                }
                                host.kernel.onAutoRefreshAnimationEnd(animation, animationOnly)
                            }
                        },
                    )
                }
                host.reboundAnimator = openAnimator
                openAnimator.start()
            }
            host.updateViceState(RefreshState.Refreshing)
            if (!taskManager.isRefreshRoundValid(scheduledDetachGen, scheduledRoundId)) {
                return false
            }
            taskManager.postOrRun(delayed.toLong(), runnable)
            return true
        }
        return false
    }

    /** 预约并执行自动加载更多拉出动画（优先委托 [ScopedAutoOpenComponent]，否则回退旧版 `autoOpen` 或内置属性动画） */
    fun autoLoadMore(
        delayed: Int,
        duration: Int,
        dragRate: Float,
        animationOnly: Boolean,
    ): Boolean {
        if (host.state === RefreshState.None &&
            host.isEnableRefreshOrLoadMore(host.enableLoadMore) &&
            !host.footerNoMoreData
        ) {
            val scheduledDetachGen = taskManager.detachGeneration
            val scheduledRoundId = taskManager.beginAutoLoadMore()
            val runnable = Runnable {
                if (!taskManager.isLoadMoreRoundValid(scheduledDetachGen, scheduledRoundId) ||
                    host.viceState !== RefreshState.Loading
                ) {
                    return@Runnable
                }
                if (host.reboundAnimator != null) {
                    animator.cancelReboundAnimator()
                }

                host.lastTouchX = host.measuredWidth / 2f
                host.kernel.setState(RefreshState.PullUpToLoad)
                if (!taskManager.isLoadMoreRoundValid(scheduledDetachGen, scheduledRoundId)) {
                    return@Runnable
                }

                // 签发本轮自动打开凭证，用于过滤离窗或取消后迟到的自定义 autoOpen 回调
                taskManager.markAutoLoadMoreOpening()

                val footer = host.refreshFooter
                if (footer is ScopedAutoOpenComponent) {
                    var callbackConsumed = false
                    val handled = footer.autoOpen(duration, dragRate, animationOnly) {
                        if (callbackConsumed || !taskManager.isLoadMoreRoundValid(scheduledDetachGen, scheduledRoundId)) {
                            return@autoOpen
                        }
                        callbackConsumed = true
                        host.kernel.onAutoLoadMoreAnimationEnd(null, animationOnly)
                    }
                    if (handled || !taskManager.isLoadMoreRoundValid(scheduledDetachGen, scheduledRoundId)) {
                        return@Runnable
                    }
                }
                if (footer?.autoOpen(duration, dragRate, animationOnly) == true ||
                    !taskManager.isLoadMoreRoundValid(scheduledDetachGen, scheduledRoundId)
                ) {
                    return@Runnable
                }

                val baseHeight = if (host.footerHeight == 0) host.footerTriggerRate else host.footerHeight.toFloat()
                val targetDragHeight = if (dragRate < 10) dragRate * baseHeight else dragRate
                val openAnimator = ValueAnimator.ofInt(host.spinner, -targetDragHeight.toInt()).apply {
                    this.duration = duration.toLong()
                    interpolator = SmartUtil(SmartUtil.INTERPOLATOR_VISCOUS_FLUID)
                    addUpdateListener { animation ->
                        if (host.reboundAnimator != null && host.refreshFooter != null) {
                            host.kernel.moveSpinner(animation.animatedValue as Int, true)
                        }
                    }
                    addListener(
                        object : AnimatorListenerAdapter() {
                            override fun onAnimationEnd(animation: Animator) {
                                if (!taskManager.isLoadMoreRoundValid(scheduledDetachGen, scheduledRoundId)) {
                                    return
                                }
                                host.kernel.onAutoLoadMoreAnimationEnd(animation, animationOnly)
                            }
                        },
                    )
                }
                host.reboundAnimator = openAnimator
                openAnimator.start()
            }
            host.updateViceState(RefreshState.Loading)
            if (!taskManager.isLoadMoreRoundValid(scheduledDetachGen, scheduledRoundId)) {
                return false
            }
            taskManager.postOrRun(delayed.toLong(), runnable)
            return true
        }
        return false
    }

    /**
     * 刷新/加载收尾瞬间若手指仍在拖动或处于嵌套滚动，伪造触摸序列将控制权平滑交接回内容视图并回收事件。
     */
    private fun handoffActiveTouchGesture(
        spinnerOffsetY: Int,
        newTouchSpinner: Int,
        downSlopOffset: Int,
    ) {
        val eventTime = currentTimeMillis()
        if (host.isBeingDragged) {
            host.touchY = host.lastTouchY
            host.touchSpinner = newTouchSpinner
            host.isBeingDragged = false
            // 预偏移 downSlopOffset（2*touchSlop）再补发 MOVE，使子视图立即越过拖动阈值无缝续接滚动
            val downEvent = obtain(
                eventTime,
                eventTime,
                MotionEvent.ACTION_DOWN,
                host.lastTouchX,
                host.lastTouchY + spinnerOffsetY + downSlopOffset,
                0,
            )
            host.superDispatchTouchEvent(downEvent)
            downEvent.recycle()
            val moveEvent = obtain(
                eventTime,
                eventTime,
                MotionEvent.ACTION_MOVE,
                host.lastTouchX,
                host.lastTouchY + spinnerOffsetY,
                0,
            )
            host.superDispatchTouchEvent(moveEvent)
            moveEvent.recycle()
        }
        if (host.nestedInProgress) {
            host.totalUnconsumed = 0
            val upEvent = obtain(
                eventTime,
                eventTime,
                MotionEvent.ACTION_UP,
                host.lastTouchX,
                host.lastTouchY,
                0,
            )
            host.superDispatchTouchEvent(upEvent)
            upEvent.recycle()
            host.nestedInProgress = false
            host.touchSpinner = 0
        }
    }
}
