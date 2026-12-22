package com.scwang.smart.refresh.layout.internal

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.MotionEvent
import android.view.animation.Interpolator
import android.widget.Scroller
import com.scwang.smart.refresh.layout.api.RefreshContent
import com.scwang.smart.refresh.layout.constant.RefreshState
import kotlin.math.abs

/**
 * [com.scwang.smart.refresh.layout.SmartRefreshLayout] 的动画与惯性协调器。
 *
 * 负责属性回弹动画 [animSpinner]、越界回弹目标判定 [animSpinnerBounce]、
 * 虚拟惯性触边监测 [computeScroll]、释放初速度惯性分流 [startFlingIfNeed] 与触摸打断判定。
 * 所有分支严格保留原版短路求值顺序，避免额外触发可覆写的 `isEnableRefreshOrLoadMore`。
 */
internal class RefreshAnimator(
    private val host: Host,
    private val taskManager: RefreshTaskManager,
) {

    /** 动画协调器访问宿主状态与动画工厂的窄接口 */
    internal interface Host {
        val spinner: Int
        val state: RefreshState
        val viceState: RefreshState
        val headerHeight: Int
        val footerHeight: Int
        val minimumVelocity: Int
        val currentVelocity: Int
        val enableRefresh: Boolean
        val enableLoadMore: Boolean
        val enableOverScrollDrag: Boolean
        val enableOverScrollBounce: Boolean
        val enableAutoLoadMore: Boolean
        val enableFooterFollowWhenNoMoreData: Boolean
        val footerNoMoreData: Boolean
        val footerNoMoreDataEffective: Boolean
        val scroller: Scroller?
        val refreshContent: RefreshContent?
        var verticalPermit: Boolean
        var animationRunnable: Runnable?
        var reboundAnimator: ValueAnimator?

        fun isLoadMoreEffective(): Boolean
        fun moveSpinner(spinner: Int, isDragging: Boolean)
        fun notifyStateChanged(state: RefreshState)
        fun setViceState(state: RefreshState)
        fun setKernelState(state: RefreshState)
        fun createAndStartFlingRunnable(velocity: Float): Runnable?
        fun createBounceRunnable(velocity: Float, smoothDistance: Int): Runnable
        fun triggerAnimSpinnerBounce(velocity: Float)
        fun invalidateView()
    }

    /** 取消当前回弹属性动画并置空 [Host.reboundAnimator] */
    fun cancelReboundAnimator(removeListeners: Boolean = false) {
        taskManager.cancelAnimator(host.reboundAnimator, removeListeners = removeListeners)
        host.reboundAnimator = null
    }

    /**
     * 启动从当前 `spinner` 到 [endSpinner] 的属性回弹动画；已在目标位置时返回 `null`。
     */
    fun animSpinner(
        endSpinner: Int,
        startDelay: Int,
        interpolator: Interpolator,
        duration: Int,
    ): ValueAnimator? {
        if (host.spinner == endSpinner) {
            return null
        }
        if (host.reboundAnimator != null) {
            cancelReboundAnimator()
        }
        host.animationRunnable = null
        val animator = ValueAnimator.ofInt(host.spinner, endSpinner).apply {
            this.duration = duration.toLong()
            this.interpolator = interpolator
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        complete(animation)
                    }

                    fun complete(animation: Animator?) {
                        if (animation != null && animation.duration == 0L) {
                            // 取消前已按约定将 duration 置为 0，用于区分自然结束与被 cancel
                            return
                        }
                        host.reboundAnimator = null
                        val currentState = host.state
                        if (host.spinner == 0 &&
                            currentState !== RefreshState.None &&
                            !currentState.isOpening &&
                            !currentState.isDragging
                        ) {
                            host.notifyStateChanged(RefreshState.None)
                        } else if (currentState !== host.viceState) {
                            // 回弹结束后将偏移期间产生的副状态对齐回主状态
                            host.setViceState(currentState)
                        }
                    }
                },
            )
            addUpdateListener { animation ->
                host.moveSpinner(animation.animatedValue as Int, false)
            }
            this.startDelay = startDelay.toLong()
        }
        host.reboundAnimator = animator
        animator.start()
        return animator
    }

    /**
     * 根据当前状态与剩余惯性速度 [velocity] 决定越界回弹目标位置并启动 `BounceRunnable`。
     */
    fun animSpinnerBounce(velocity: Float) {
        if (host.reboundAnimator != null) {
            return
        }
        val state = host.state
        val smoothDistance = when {
            velocity > 0 && (state === RefreshState.Refreshing || state === RefreshState.TwoLevel) -> {
                // 顶部刷新/二楼态下触顶回弹停留在 Header 高度
                host.headerHeight
            }

            velocity < 0 && (state === RefreshState.Loading ||
                (host.enableFooterFollowWhenNoMoreData && host.footerNoMoreData && host.footerNoMoreDataEffective && host.isLoadMoreEffective()) ||
                (host.enableAutoLoadMore && !host.footerNoMoreData && host.isLoadMoreEffective() && state !== RefreshState.Refreshing)) -> {
                // 加载中、无更多数据跟随或自动加载触底时，惯性展开至 -footerHeight
                -host.footerHeight
            }

            host.spinner == 0 && host.enableOverScrollBounce -> 0
            else -> return
        }
        host.animationRunnable = host.createBounceRunnable(velocity, smoothDistance)
    }

    /**
     * 配合虚拟 [Scroller] 监测内容列表是否惯性触边；触达顶部/底部边界且存在剩余速度时触发越界回弹。
     */
    fun computeScroll() {
        val scroller = host.scroller ?: return
        if (scroller.computeScrollOffset()) {
            val finalY = scroller.finalY
            val refreshContent = host.refreshContent
            if (refreshContent != null &&
                ((finalY < 0 && (host.enableRefresh || host.enableOverScrollDrag) && refreshContent.canRefresh()) ||
                    (finalY > 0 && (host.enableLoadMore || host.enableOverScrollDrag) && refreshContent.canLoadMore()))
            ) {
                // verticalPermit 在首帧为 false，避免起手已处边界时立刻误触回弹；滚动后触边才真正消费剩余速度
                if (host.verticalPermit) {
                    val bounceVelocity = if (finalY > 0) -scroller.currVelocity else scroller.currVelocity
                    host.triggerAnimSpinnerBounce(bounceVelocity)
                }
                scroller.forceFinished(true)
            } else {
                host.verticalPermit = true
                host.invalidateView()
            }
        }
    }

    /**
     * 按松手初速度分流惯性行为：反向推回时启动 `FlingRunnable` 衰减收起，同向滑向边界时启动虚拟 `Scroller.fling` 监测触边。
     *
     * @return `true` 表示本层已接管并拦截嵌套滚动 Fling
     */
    fun startFlingIfNeed(flingVelocity: Float): Boolean {
        val resolvedVelocity = if (flingVelocity == 0f) host.currentVelocity.toFloat() else flingVelocity
        if (abs(resolvedVelocity) > host.minimumVelocity) {
            val spinner = host.spinner
            val state = host.state
            if ((resolvedVelocity * spinner) < 0) {
                // 速度与当前位移反号（趋向归零）：刷新/加载/无更多数据态不会自动回弹，由 FlingRunnable 衰减收起并续接列表滚动
                if (state === RefreshState.Refreshing || state === RefreshState.Loading ||
                    (spinner < 0 && host.footerNoMoreData)
                ) {
                    host.animationRunnable = host.createAndStartFlingRunnable(resolvedVelocity)
                    return true
                } else if (state.isReleaseToOpening) {
                    // 即将进入刷新/加载打开态时拦截嵌套 Fling，防止内容抢跑
                    return true
                }
            }
            if ((resolvedVelocity < 0 && ((host.enableOverScrollBounce && (host.enableLoadMore || host.enableOverScrollDrag)) ||
                        (state === RefreshState.Loading && spinner >= 0) ||
                        (host.enableAutoLoadMore && host.isLoadMoreEffective()))) ||
                (resolvedVelocity > 0 && ((host.enableOverScrollBounce && (host.enableRefresh || host.enableOverScrollDrag)) ||
                        (state === RefreshState.Refreshing && spinner <= 0)))
            ) {
                // 同步起跑虚拟 Scroller.fling，在后续 computeScroll 帧中检测内容何时触边
                val scroller = host.scroller!!
                host.verticalPermit = false
                scroller.fling(0, 0, 0, (-resolvedVelocity).toInt(), 0, 0, -Int.MAX_VALUE, Int.MAX_VALUE)
                scroller.computeScrollOffset()
                host.invalidateView()
            }
        }
        return false
    }

    /**
     * 在 `ACTION_DOWN` 时尝试打断可取消回弹动画并切回拖动状态。
     *
     * @return `true` 表示存在不可打断的完成/释放打开动画，调用方应屏蔽本次触摸
     */
    fun interceptAnimatorByAction(action: Int): Boolean {
        if (action == MotionEvent.ACTION_DOWN) {
            if (host.reboundAnimator != null) {
                val state = host.state
                if (state.isFinishing ||
                    state === RefreshState.TwoLevelReleased ||
                    state === RefreshState.RefreshReleased ||
                    state === RefreshState.LoadReleased
                ) {
                    return true
                }
                if (state === RefreshState.PullDownCanceled) {
                    host.setKernelState(RefreshState.PullDownToRefresh)
                } else if (state === RefreshState.PullUpCanceled) {
                    host.setKernelState(RefreshState.PullUpToLoad)
                }
                cancelReboundAnimator()
            }
            host.animationRunnable = null
        }
        return host.reboundAnimator != null
    }
}
