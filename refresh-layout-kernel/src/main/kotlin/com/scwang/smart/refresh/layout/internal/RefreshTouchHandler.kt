package com.scwang.smart.refresh.layout.internal

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.MotionEvent.obtain
import android.view.VelocityTracker
import android.view.ViewGroup
import android.view.ViewParent
import android.widget.Scroller
import androidx.core.view.ViewCompat
import com.scwang.smart.refresh.layout.api.RefreshComponent
import com.scwang.smart.refresh.layout.api.RefreshContent
import com.scwang.smart.refresh.layout.constant.RefreshState
import java.lang.System.currentTimeMillis
import kotlin.math.abs

/**
 * [com.scwang.smart.refresh.layout.SmartRefreshLayout] 的触摸与手势分发处理器。
 *
 * 编排多点触控焦点计算、嵌套滚动期间水平拖动辅助、收尾态短时点击补偿，
 * 以及传统滚动模式下的 45° 方向锁定、越过 0 点伪造事件交接与松手速度/回弹收尾。
 * 通过宿主单一 [Host] 实例交互，保证高频 `MotionEvent` 热路径零额外分配。
 */
@SuppressLint("RestrictedApi")
internal class RefreshTouchHandler(
    private val host: Host,
    private val taskManager: RefreshTaskManager,
) {

    /** 触摸处理器访问宿主状态与可覆写入口的窄接口 */
    internal interface Host {
        val isEnabled: Boolean
        val width: Int
        val measuredHeight: Int
        val parent: ViewParent?
        val touchSlop: Int
        val maximumVelocity: Int
        val spinner: Int
        var lastSpinner: Int
        var touchSpinner: Int
        var currentVelocity: Int
        var touchX: Float
        var touchY: Float
        var lastTouchX: Float
        var lastTouchY: Float
        var lastTouchXOnActionDown: Float
        var lastTouchYOnActionDown: Float
        var lastTimeOnActionDown: Long
        var dragDirection: Char
        var isBeingDragged: Boolean
        var superDispatchTouchEventFlag: Boolean
        var enableDisallowIntercept: Boolean
        val enableRefresh: Boolean
        val enableLoadMore: Boolean
        val enableOverScrollDrag: Boolean
        val disableContentWhenRefresh: Boolean
        val disableContentWhenLoading: Boolean
        val headerNeedTouchEventWhenRefreshing: Boolean
        val footerNeedTouchEventWhenLoading: Boolean
        val twoLevelBottomPullUpToCloseRate: Float
        val nestedInProgress: Boolean
        val totalUnconsumed: Int
        var footerLocked: Boolean
        val state: RefreshState
        val viceState: RefreshState
        val refreshHeader: RefreshComponent?
        val refreshFooter: RefreshComponent?
        val refreshContent: RefreshContent?
        val scroller: Scroller?
        var falsifyEvent: MotionEvent?

        fun ensureVelocityTracker(): VelocityTracker
        fun recycleVelocityTracker()
        fun isRefreshEffective(): Boolean
        fun isLoadMoreEffective(): Boolean
        fun superDispatchTouchEvent(e: MotionEvent): Boolean
        fun superRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean)
        fun interceptAnimatorByAction(action: Int): Boolean
        fun startFlingIfNeed(flingVelocity: Float): Boolean
        fun moveSpinnerInfinitely(spinner: Float)
        fun setKernelState(state: RefreshState)
        fun overSpinner()
    }

    /**
     * 沿用官方 SwipeRefreshLayout 策略：仅当内容滚动视图启用了嵌套滚动时才放行父拦截禁用，
     * 防止非嵌套滚动控件抢占竖直下拉手势。
     */
    fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        val target = host.refreshContent?.getScrollableView()
        if (target != null && ViewCompat.isNestedScrollingEnabled(target)) {
            host.enableDisallowIntercept = disallowIntercept
            host.superRequestDisallowInterceptTouchEvent(disallowIntercept)
        }
    }

    /** 离窗时清理拖动状态、伪造事件与速度追踪器，避免状态残留到重挂载后的下一轮手势 */
    fun resetOnDetach() {
        host.isBeingDragged = false
        host.dragDirection = 'n'
        host.superDispatchTouchEventFlag = false
        host.enableDisallowIntercept = false
        host.lastSpinner = 0
        host.touchSpinner = 0
        host.currentVelocity = 0
        host.scroller?.forceFinished(true)
        host.falsifyEvent?.recycle()
        host.falsifyEvent = null
        host.recycleVelocityTracker()
    }

    /** 核心触摸事件分发入口 */
    fun dispatchTouchEvent(e: MotionEvent): Boolean {
        // 计算多点触控焦点坐标；切指时同步平移 touchY 避免画面跳动
        val action = e.actionMasked
        val pointerUp = action == MotionEvent.ACTION_POINTER_UP
        val liftedPointerIndex = if (pointerUp) e.actionIndex else -1

        var sumX = 0f
        var sumY = 0f
        val pointerCount = e.pointerCount
        for (i in 0 until pointerCount) {
            if (liftedPointerIndex == i) continue
            sumX += e.getX(i)
            sumY += e.getY(i)
        }
        val activePointerCount = if (pointerUp) pointerCount - 1 else pointerCount
        if (activePointerCount <= 0) {
            return host.superDispatchTouchEvent(e)
        }
        val touchX = sumX / activePointerCount
        val touchY = sumY / activePointerCount
        if ((action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_POINTER_DOWN) &&
            host.isBeingDragged
        ) {
            host.touchY += touchY - host.lastTouchY
        }
        host.lastTouchX = touchX
        host.lastTouchY = touchY

        if (action == MotionEvent.ACTION_DOWN) {
            // 记录按下坐标与时间，用于 isFinishing 阶段识别短时小位移点击（issues/1540）
            host.lastTouchXOnActionDown = touchX
            host.lastTouchYOnActionDown = touchY
            host.lastTimeOnActionDown = currentTimeMillis()
        }

        val state = host.state
        val initialDetachGen = taskManager.detachGeneration
        if (host.nestedInProgress) {
            return dispatchDuringNestedScroll(e, action)
        } else if (!host.isEnabled ||
            (!host.enableRefresh && !host.enableLoadMore && !host.enableOverScrollDrag) ||
            (host.headerNeedTouchEventWhenRefreshing && (state.isOpening || state.isFinishing) && state.isHeader) ||
            (host.footerNeedTouchEventWhenLoading && (state.isOpening || state.isFinishing) && state.isFooter)
        ) {
            return host.superDispatchTouchEvent(e)
        } else if (state.isFinishing) {
            // 收尾动画期间禁止拖动列表，但补偿 <500ms 且位移小于 touchSlop 的点击事件（issues/1540）
            if (action == MotionEvent.ACTION_UP) {
                if (currentTimeMillis() - host.lastTimeOnActionDown < 500) {
                    val dx = touchX - host.lastTouchXOnActionDown
                    val dy = touchY - host.lastTouchYOnActionDown
                    val touchSlop = host.touchSlop
                    if (abs(dx) < touchSlop && abs(dy) < touchSlop) {
                        e.action = MotionEvent.ACTION_DOWN
                        host.superDispatchTouchEvent(e)
                        if (taskManager.isDetachedSince(initialDetachGen)) {
                            return true
                        }
                        e.action = MotionEvent.ACTION_UP
                        return host.superDispatchTouchEvent(e)
                    }
                }
            }
            // 吞掉触摸以保持后续 MOVE/UP 继续到达本层
            return true
        }

        // 不可打断动画或刷新/加载期禁用内容操作时直接拦截
        if (host.interceptAnimatorByAction(action) ||
            taskManager.isDetachedSince(initialDetachGen) ||
            (host.state === RefreshState.Loading && host.disableContentWhenLoading) ||
            (host.state === RefreshState.Refreshing && host.disableContentWhenRefresh)
        ) {
            return false
        }

        when (action) {
            MotionEvent.ACTION_DOWN -> return handleActionDown(e, touchX, touchY)
            MotionEvent.ACTION_MOVE -> {
                if (handleActionMove(e, touchX, touchY)) {
                    return true
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (handleActionUpOrCancel(e, action, touchY)) {
                    return true
                }
            }
        }
        return host.superDispatchTouchEvent(e)
    }

    /** 嵌套滚动进行中透传触摸事件，并在竖直未消费时向支持水平拖动的 Header/Footer 派发横向进度 */
    private fun dispatchDuringNestedScroll(e: MotionEvent, action: Int): Boolean {
        val initialDetachGen = taskManager.detachGeneration
        val totalUnconsumed = host.totalUnconsumed
        val handled = host.superDispatchTouchEvent(e)
        if (taskManager.isDetachedSince(initialDetachGen)) {
            return handled
        }
        if (action == MotionEvent.ACTION_MOVE && totalUnconsumed == host.totalUnconsumed) {
            val offsetX = host.lastTouchX.toInt()
            val offsetMax = host.width
            val percentX = host.lastTouchX / (if (offsetMax == 0) 1 else offsetMax)
            val refreshHeader = host.refreshHeader
            val refreshFooter = host.refreshFooter
            if (host.isRefreshEffective() && host.spinner > 0 &&
                refreshHeader != null && refreshHeader.isSupportHorizontalDrag()
            ) {
                refreshHeader.onHorizontalDrag(percentX, offsetX, offsetMax)
            } else if (host.isLoadMoreEffective() && host.spinner < 0 &&
                refreshFooter != null && refreshFooter.isSupportHorizontalDrag()
            ) {
                refreshFooter.onHorizontalDrag(percentX, offsetX, offsetMax)
            }
        }
        return handled
    }

    /** 处理 `ACTION_DOWN`：重置手势基准、检测二楼非底部禁用区域，并将落点交给 [RefreshContent] 定位可滚子视图 */
    private fun handleActionDown(e: MotionEvent, touchX: Float, touchY: Float): Boolean {
        val initialDetachGen = taskManager.detachGeneration
        host.currentVelocity = 0
        host.ensureVelocityTracker().addMovement(e)
        host.scroller?.forceFinished(true)
        host.touchX = touchX
        host.touchY = touchY
        host.lastSpinner = 0
        host.touchSpinner = host.spinner
        host.isBeingDragged = false
        host.enableDisallowIntercept = false

        val superHandled = host.superDispatchTouchEvent(e)
        if (taskManager.isDetachedSince(initialDetachGen)) {
            return superHandled
        }
        host.superDispatchTouchEventFlag = superHandled
        if (host.state === RefreshState.TwoLevel &&
            host.touchY < host.measuredHeight * (1 - host.twoLevelBottomPullUpToCloseRate)
        ) {
            // 二楼非底部区域锁定为水平方向，防止误上拉关闭二楼
            host.dragDirection = 'h'
            return superHandled
        }
        host.refreshContent?.onActionDown(e)
        return true
    }

    /**
     * 处理 `ACTION_MOVE`：
     * 1. 未拖动前按 45° 角区分竖直/水平手势，满足边界条件时进入拖动并抵消 `touchSlop` 跳变；
     * 2. 拖动中若反向越过 0 点，伪造 `DOWN`/`MOVE`/`CANCEL` 序列将剩余位移无缝交接给内容滚动。
     */
    private fun handleActionMove(e: MotionEvent, touchX: Float, touchY: Float): Boolean {
        val initialDetachGen = taskManager.detachGeneration
        val dx = touchX - host.touchX
        var dy = touchY - host.touchY
        host.ensureVelocityTracker().addMovement(e)
        val refreshContent = host.refreshContent
        val touchSlop = host.touchSlop
        if (!host.isBeingDragged && !host.enableDisallowIntercept && host.dragDirection != 'h' && refreshContent != null) {
            if (host.dragDirection == 'v' || (abs(dy) >= touchSlop && abs(dx) < abs(dy))) {
                host.dragDirection = 'v'
                if (dy > 0 && (host.spinner < 0 || ((host.enableOverScrollDrag || host.enableRefresh) && refreshContent.canRefresh()))) {
                    if (taskManager.isDetachedSince(initialDetachGen)) {
                        return true
                    }
                    host.isBeingDragged = true
                    // 扣除触发阈值防止首帧位移突跳
                    host.touchY = touchY - touchSlop
                } else if (dy < 0 && (host.spinner > 0 || ((host.enableOverScrollDrag || host.enableLoadMore) && ((host.state === RefreshState.Loading && host.footerLocked) || refreshContent.canLoadMore())))) {
                    if (taskManager.isDetachedSince(initialDetachGen)) {
                        return true
                    }
                    host.isBeingDragged = true
                    host.touchY = touchY + touchSlop
                }
                if (taskManager.isDetachedSince(initialDetachGen)) {
                    return true
                }
                if (host.isBeingDragged) {
                    dy = touchY - host.touchY
                    if (host.superDispatchTouchEventFlag) {
                        // 子视图已接收 ACTION_DOWN，补发 ACTION_CANCEL 清除其按压/波纹态
                        e.action = MotionEvent.ACTION_CANCEL
                        host.superDispatchTouchEvent(e)
                        if (taskManager.isDetachedSince(initialDetachGen)) {
                            return true
                        }
                    }
                    host.setKernelState(
                        if (host.spinner > 0 || (host.spinner == 0 && dy > 0)) {
                            RefreshState.PullDownToRefresh
                        } else {
                            RefreshState.PullUpToLoad
                        },
                    )
                    if (taskManager.isDetachedSince(initialDetachGen)) {
                        return true
                    }
                    // 通知父容器不要拦截后续竖直拖动事件（issues/580）
                    (host.parent as? ViewGroup)?.requestDisallowInterceptTouchEvent(true)
                }
            } else if (abs(dx) >= touchSlop && abs(dx) > abs(dy) && host.dragDirection != 'v') {
                // 锁定为水平滑动，本轮手势不再接管下拉刷新或上拉加载
                host.dragDirection = 'h'
            }
        }
        if (host.isBeingDragged) {
            var targetSpinner = dy.toInt() + host.touchSpinner
            val viceState = host.viceState
            if ((viceState.isHeader && (targetSpinner < 0 || host.lastSpinner < 0)) ||
                (viceState.isFooter && (targetSpinner > 0 || host.lastSpinner > 0))
            ) {
                // 拖动越过 0 点：先归零 spinner，再通过伪造触摸流驱动内容视图顺畅滚动
                host.lastSpinner = targetSpinner
                val eventTime = e.eventTime
                if (host.falsifyEvent == null) {
                    val downEvent = obtain(eventTime, eventTime, MotionEvent.ACTION_DOWN, host.touchX + dx, host.touchY, 0)
                    host.falsifyEvent = downEvent
                    host.superDispatchTouchEvent(downEvent)
                    if (taskManager.isDetachedSince(initialDetachGen)) {
                        return true
                    }
                }
                val moveEvent = obtain(eventTime, eventTime, MotionEvent.ACTION_MOVE, host.touchX + dx, host.touchY + targetSpinner, 0)
                host.superDispatchTouchEvent(moveEvent)
                if (taskManager.isDetachedSince(initialDetachGen)) {
                    moveEvent.recycle()
                    return true
                }
                if (host.footerLocked && dy > touchSlop && host.spinner < 0) {
                    host.footerLocked = false
                }
                if (targetSpinner > 0 && (host.enableOverScrollDrag || host.enableRefresh) && host.refreshContent!!.canRefresh()) {
                    if (taskManager.isDetachedSince(initialDetachGen)) {
                        moveEvent.recycle()
                        return true
                    }
                    host.lastTouchY = touchY
                    host.touchY = touchY
                    targetSpinner = 0
                    host.touchSpinner = 0
                    host.setKernelState(RefreshState.PullDownToRefresh)
                } else if (targetSpinner < 0 && (host.enableOverScrollDrag || host.enableLoadMore) && host.refreshContent!!.canLoadMore()) {
                    if (taskManager.isDetachedSince(initialDetachGen)) {
                        moveEvent.recycle()
                        return true
                    }
                    host.lastTouchY = touchY
                    host.touchY = touchY
                    targetSpinner = 0
                    host.touchSpinner = 0
                    host.setKernelState(RefreshState.PullUpToLoad)
                }
                if (taskManager.isDetachedSince(initialDetachGen)) {
                    moveEvent.recycle()
                    return true
                }
                val updatedViceState = host.viceState
                if ((updatedViceState.isHeader && targetSpinner < 0) || (updatedViceState.isFooter && targetSpinner > 0)) {
                    moveEvent.recycle()
                    if (host.spinner != 0) {
                        host.moveSpinnerInfinitely(0f)
                    }
                    return true
                } else {
                    // 内容重新触边切回本层拉动：取消伪造流并释放 falsifyEvent
                    val activeFalsifyEvent = host.falsifyEvent
                    if (activeFalsifyEvent != null) {
                        activeFalsifyEvent.recycle()
                        host.falsifyEvent = null
                        moveEvent.action = MotionEvent.ACTION_CANCEL
                        host.superDispatchTouchEvent(moveEvent)
                        if (taskManager.isDetachedSince(initialDetachGen)) {
                            moveEvent.recycle()
                            return true
                        }
                    }
                }
                moveEvent.recycle()
            }
            host.moveSpinnerInfinitely(targetSpinner.toFloat())
            return true
        } else if (host.footerLocked && dy > touchSlop && host.spinner < 0) {
            host.footerLocked = false
        }
        return false
    }

    /** 处理 `ACTION_UP`/`ACTION_CANCEL`：结算松手速度与惯性、补发伪造流结束事件并触发 `overSpinner` */
    private fun handleActionUpOrCancel(e: MotionEvent, action: Int, touchY: Float): Boolean {
        val initialDetachGen = taskManager.detachGeneration
        val tracker = host.ensureVelocityTracker()
        if (action == MotionEvent.ACTION_UP) {
            tracker.addMovement(e)
            tracker.computeCurrentVelocity(1000, host.maximumVelocity.toFloat())
            host.currentVelocity = tracker.yVelocity.toInt()
            host.startFlingIfNeed(0f)
            if (taskManager.isDetachedSince(initialDetachGen)) {
                return true
            }
        }
        tracker.clear()
        host.dragDirection = 'n'
        val activeFalsifyEvent = host.falsifyEvent
        if (activeFalsifyEvent != null) {
            activeFalsifyEvent.recycle()
            host.falsifyEvent = null
            val eventTime = e.eventTime
            val endEvent = obtain(eventTime, eventTime, action, host.touchX, touchY, 0)
            host.superDispatchTouchEvent(endEvent)
            endEvent.recycle()
            if (taskManager.isDetachedSince(initialDetachGen)) {
                return true
            }
        }
        host.overSpinner()
        if (taskManager.isDetachedSince(initialDetachGen)) {
            return true
        }
        if (host.isBeingDragged) {
            host.isBeingDragged = false
            return true
        }
        return false
    }
}
