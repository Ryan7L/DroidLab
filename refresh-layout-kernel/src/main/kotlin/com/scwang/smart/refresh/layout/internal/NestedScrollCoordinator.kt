package com.scwang.smart.refresh.layout.internal

import android.view.View
import android.view.ViewParent
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.NestedScrollingParent
import androidx.core.view.NestedScrollingParent3
import androidx.core.view.NestedScrollingParentHelper
import androidx.core.view.ViewCompat
import com.scwang.smart.refresh.layout.TrackingNestedScrollingChildHelper
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.listener.ScrollBoundaryDecider
import kotlin.math.abs

/**
 * [com.scwang.smart.refresh.layout.SmartRefreshLayout] 的嵌套滚动协调器。
 *
 * 统一编排 `NestedScrollingParent3` / `Parent2` / `Parent` 的触摸与非触摸事件分发、
 * 外层 Parent3 与旧版父容器的消费隔离，以及脱离窗口时的状态清理；临时缓冲全部实例复用以保持热路径零分配。
 */
internal class NestedScrollCoordinator(
    private val host: Host,
) {

    /**
     * 访问宿主状态与行为的窄接口；读写实时穿透至宿主字段，确保子类覆写 `protected` 成员时行为一致。
     */
    internal interface Host {
        val hostView: View
        val nestedChild: NestedScrollingChildHelper
        val nestedParent: NestedScrollingParentHelper
        val parentOffsetInWindow: IntArray
        val isEnabled: Boolean
        val isNestedScrollingEnabled: Boolean
        val enableOverScrollDrag: Boolean
        val enableRefresh: Boolean
        val enableLoadMore: Boolean
        var footerLocked: Boolean
        var totalUnconsumed: Int
        var nestedInProgress: Boolean
        val spinner: Int
        val viceState: RefreshState
        val contentView: View?
        val scrollBoundaryDecider: ScrollBoundaryDecider?

        fun interceptAnimatorOnDown()
        fun moveSpinnerInfinitely(spinner: Float)
        fun setKernelState(state: RefreshState)
        fun onOverSpinner()
        fun dispatchLegacyOnNestedScroll(
            target: View,
            dxConsumed: Int,
            dyConsumed: Int,
            dxUnconsumed: Int,
            dyUnconsumed: Int,
        )
    }

    /** 兼容 v1/v2 `onNestedScroll` 入口的复用消费数组 */
    private val legacyV2ConsumedBuffer: IntArray = IntArray(2)

    /** 隔离旧版非 `NestedScrollingParent3` 外层父容器默认填满 `consumed` 的临时消费数组 */
    private val legacyParentConsumedBuffer: IntArray = IntArray(2)

    /** 同步执行 v3 `onNestedScroll(TYPE_TOUCH)` 期间向旧版 5 参入口透传的消费数组 */
    private var currentNestedScrollConsumed: IntArray? = null

    /**
     * 单调递增的触摸嵌套滚动轮次标识。
     *
     * 在新一轮触摸开始、停止滚动或脱离窗口时递增，防止同步回调（如 `onStateChanged`）
     * 触发 detach/stop 后旧事件继续推进位移。
     */
    var touchScrollSessionId: Long = 0L
        private set

    /** 判断是否允许承接 `TYPE_TOUCH` 垂直嵌套滚动 */
    fun canStartTouchNestedScroll(axes: Int): Boolean {
        val isVertical = (axes and ViewCompat.SCROLL_AXIS_VERTICAL) != 0
        return host.isEnabled &&
            host.isNestedScrollingEnabled &&
            isVertical &&
            (host.enableOverScrollDrag || host.enableRefresh || host.enableLoadMore)
    }

    /** 仅当存在外层父容器接管非触摸（惯性）嵌套滚动时，向下承接并向上透传 */
    fun startNonTouchNestedScroll(axes: Int, type: Int): Boolean {
        val isVertical = (axes and ViewCompat.SCROLL_AXIS_VERTICAL) != 0
        return host.isEnabled &&
            host.isNestedScrollingEnabled &&
            isVertical &&
            host.nestedChild.startNestedScroll(axes and ViewCompat.SCROLL_AXIS_VERTICAL, type)
    }

    /** 承接触摸嵌套滚动：刷新轮次、同步初始 `totalUnconsumed` 并尝试打断可取消动画 */
    fun onTouchNestedScrollAccepted(child: View, target: View, axes: Int) {
        touchScrollSessionId++
        host.nestedParent.onNestedScrollAccepted(child, target, axes, ViewCompat.TYPE_TOUCH)
        host.nestedChild.startNestedScroll(axes and ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH)

        host.totalUnconsumed = host.spinner
        host.nestedInProgress = true

        host.interceptAnimatorOnDown()
    }

    /** 承接非触摸嵌套滚动并向上级联启动 */
    fun onNonTouchNestedScrollAccepted(child: View, target: View, axes: Int, type: Int) {
        host.nestedParent.onNestedScrollAccepted(child, target, axes, type)
        host.nestedChild.startNestedScroll(axes and ViewCompat.SCROLL_AXIS_VERTICAL, type)
    }

    /**
     * 触摸前置滚动消费：当 Header/Footer 已拉出且正在往回推，或 Footer 处于锁定上拉态时，
     * 本层优先消费 `dy`，再将剩余距离继续向上分发给外层父容器。
     */
    fun onTouchNestedPreScroll(dx: Int, dy: Int, consumed: IntArray) {
        val sessionId = touchScrollSessionId
        var consumedY = 0
        val totalUnconsumed = host.totalUnconsumed

        // dy 与 totalUnconsumed 同号表示当前位移正在被反向推回（如 Header 拉出时上滑）
        if ((dy * totalUnconsumed) > 0) {
            val nextUnconsumed: Int
            if (abs(dy) > abs(totalUnconsumed)) {
                consumedY = totalUnconsumed
                nextUnconsumed = 0
            } else {
                consumedY = dy
                nextUnconsumed = totalUnconsumed - dy
            }
            host.totalUnconsumed = nextUnconsumed
            host.moveSpinnerInfinitely(nextUnconsumed.toFloat())
            if (touchScrollSessionId != sessionId) {
                return
            }
        } else if (dy > 0 && host.footerLocked) {
            // Footer 锁定时上滑强制由布局消费，防止列表反向抢占滚动
            consumedY = dy
            val nextUnconsumed = totalUnconsumed - dy
            host.totalUnconsumed = nextUnconsumed
            host.moveSpinnerInfinitely(nextUnconsumed.toFloat())
            if (touchScrollSessionId != sessionId) {
                return
            }
        }

        // 将本层未消费的剩余滚动向上分发给外层嵌套父容器
        host.nestedChild.dispatchNestedPreScroll(dx, dy - consumedY, consumed, null, ViewCompat.TYPE_TOUCH)
        if (touchScrollSessionId != sessionId) {
            return
        }
        consumed[1] += consumedY
    }

    /** 非触摸前置滚动直接透传给外层嵌套父容器 */
    fun onNonTouchNestedPreScroll(dx: Int, dy: Int, consumed: IntArray, type: Int) {
        host.nestedChild.dispatchNestedPreScroll(dx, dy, consumed, null, type)
    }

    /** 旧版 5 参触摸滚动入口：复用 v3 透传的 `consumed` 或内部兼容缓冲执行消费 */
    fun onTouchNestedScrollV1(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
    ) {
        val consumed = currentNestedScrollConsumed ?: legacyV2ConsumedBuffer.apply {
            this[0] = 0
            this[1] = 0
        }
        dispatchTouchNestedScroll(
            dxConsumed = dxConsumed,
            dyConsumed = dyConsumed,
            dxUnconsumed = dxUnconsumed,
            dyUnconsumed = dyUnconsumed,
            consumed = consumed,
        )
    }

    /** 非触摸惯性滚动仅向上透传给外层父容器，不拉动 Header/Footer 以免与 `onNestedPreFling`/`BounceRunnable` 冲突 */
    fun onNonTouchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        type: Int,
        consumed: IntArray?,
    ) {
        host.nestedChild.dispatchNestedScroll(
            dxConsumed,
            dyConsumed,
            dxUnconsumed,
            dyUnconsumed,
            host.parentOffsetInWindow,
            type,
            consumed,
        )
    }

    /** v3 嵌套滚动统一入口：触摸事件借道旧版 5 参可覆写方法以兼顾子类覆写与消费回传 */
    fun onNestedScrollV3(
        target: View,
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        type: Int,
        consumed: IntArray,
    ) {
        if (type != ViewCompat.TYPE_TOUCH) {
            onNonTouchNestedScroll(
                dxConsumed = dxConsumed,
                dyConsumed = dyConsumed,
                dxUnconsumed = dxUnconsumed,
                dyUnconsumed = dyUnconsumed,
                type = type,
                consumed = consumed,
            )
            return
        }
        val previousConsumed = currentNestedScrollConsumed
        currentNestedScrollConsumed = consumed
        try {
            host.dispatchLegacyOnNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed)
        } finally {
            currentNestedScrollConsumed = previousConsumed
        }
    }

    /** 结束触摸嵌套滚动并触发松手回弹决策 */
    fun onTouchStopNestedScroll(target: View) {
        touchScrollSessionId++
        host.nestedParent.onStopNestedScroll(target, ViewCompat.TYPE_TOUCH)
        host.nestedInProgress = false
        host.totalUnconsumed = 0
        host.onOverSpinner()
        host.nestedChild.stopNestedScroll(ViewCompat.TYPE_TOUCH)
    }

    /** 结束非触摸嵌套滚动并向上级联停止 */
    fun onNonTouchStopNestedScroll(target: View, type: Int) {
        host.nestedParent.onStopNestedScroll(target, type)
        host.nestedChild.stopNestedScroll(type)
    }

    /**
     * 视图脱离窗口时清空父子两端触摸与非触摸绑定状态并递增 [touchScrollSessionId]。
     *
     * 不触发正常松手时的 [Host.onOverSpinner]，防止离窗期间意外启动刷新或回弹动画。
     */
    fun resetOnDetach() {
        touchScrollSessionId++
        val hostView = host.hostView
        host.nestedChild.stopNestedScroll(ViewCompat.TYPE_TOUCH)
        host.nestedChild.stopNestedScroll(ViewCompat.TYPE_NON_TOUCH)
        host.nestedParent.onStopNestedScroll(hostView, ViewCompat.TYPE_TOUCH)
        host.nestedParent.onStopNestedScroll(hostView, ViewCompat.TYPE_NON_TOUCH)
        host.nestedInProgress = false
        host.totalUnconsumed = 0
        val parentOffsetInWindow = host.parentOffsetInWindow
        parentOffsetInWindow[0] = 0
        parentOffsetInWindow[1] = 0
        currentNestedScrollConsumed = null
    }

    /**
     * 分发 `TYPE_TOUCH` 未消费滚动：先让外层父容器按 v3 或旧版协议消费，再由本层拉动 Header/Footer。
     */
    private fun dispatchTouchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        consumed: IntArray,
    ) {
        val sessionId = touchScrollSessionId
        val nestedChild = host.nestedChild
        val parentOffset = host.parentOffsetInWindow
        val hasNestedParent = nestedChild.hasNestedScrollingParent(ViewCompat.TYPE_TOUCH)
        parentOffset[0] = 0
        parentOffset[1] = 0

        val remainingDy: Int
        if (!hasNestedParent) {
            remainingDy = dyUnconsumed
        } else if (isActiveNestedParentV3()) {
            val consumedBeforeY = consumed[1]
            nestedChild.dispatchNestedScroll(
                dxConsumed,
                dyConsumed,
                dxUnconsumed,
                dyUnconsumed,
                parentOffset,
                ViewCompat.TYPE_TOUCH,
                consumed,
            )
            if (touchScrollSessionId != sessionId) {
                return
            }
            // Parent3 显式回报了消费量时以差值为准，否则回退用窗口偏移推导剩余距离
            val parentConsumedY = consumed[1] - consumedBeforeY
            remainingDy = if (parentConsumedY != 0) {
                dyUnconsumed - parentConsumedY
            } else {
                dyUnconsumed + parentOffset[1]
            }
        } else {
            // 外层为 Parent1/Parent2 时 ViewParentCompat 会将 dyUnconsumed 整段写入 consumed[1]，
            // 需用隔离缓冲承接并改由窗口偏移推算真实外层位移，防止本层误判已被全额消费
            legacyParentConsumedBuffer[0] = 0
            legacyParentConsumedBuffer[1] = 0
            nestedChild.dispatchNestedScroll(
                dxConsumed,
                dyConsumed,
                dxUnconsumed,
                dyUnconsumed,
                parentOffset,
                ViewCompat.TYPE_TOUCH,
                legacyParentConsumedBuffer,
            )
            if (touchScrollSessionId != sessionId) {
                return
            }
            val parentMovedY = -parentOffset[1]
            consumed[1] += parentMovedY
            remainingDy = dyUnconsumed + parentOffset[1]
        }

        val contentView = host.contentView
        val boundaryDecider = host.scrollBoundaryDecider
        val totalUnconsumed = host.totalUnconsumed
        val canPullDown = remainingDy < 0 &&
            (host.enableRefresh || host.enableOverScrollDrag) &&
            (totalUnconsumed != 0 || boundaryDecider == null || (contentView != null && boundaryDecider.canRefresh(contentView)))
        if (touchScrollSessionId != sessionId) {
            return
        }
        val canPullUp = remainingDy > 0 &&
            (host.enableLoadMore || host.enableOverScrollDrag) &&
            (totalUnconsumed != 0 || boundaryDecider == null || (contentView != null && boundaryDecider.canLoadMore(contentView)))
        if (touchScrollSessionId != sessionId) {
            return
        }
        if (canPullDown || canPullUp) {
            val viceState = host.viceState
            if (viceState === RefreshState.None || viceState.isOpening) {
                host.setKernelState(if (remainingDy > 0) RefreshState.PullUpToLoad else RefreshState.PullDownToRefresh)
                if (touchScrollSessionId != sessionId) {
                    return
                }
                if (!hasNestedParent) {
                    host.hostView.parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
            val nextUnconsumed = totalUnconsumed - remainingDy
            host.totalUnconsumed = nextUnconsumed
            host.moveSpinnerInfinitely(nextUnconsumed.toFloat())
            if (touchScrollSessionId != sessionId) {
                return
            }
            // 回写本层消费量，防止 Android 12+ 子 RecyclerView 叠加触发系统 Stretch EdgeEffect
            consumed[1] += remainingDy
        }

        if (host.footerLocked && dyConsumed < 0) {
            // 列表内容向下滚动时解除 Footer 锁定态
            host.footerLocked = false
        }
    }

    /**
     * 判断当前承接 `TYPE_TOUCH` 垂直嵌套滚动的外层父容器是否实现了 [NestedScrollingParent3]。
     *
     * 优先读取 [TrackingNestedScrollingChildHelper] 按滚动类型精确记录的绑定引用，
     * 避免多层混合嵌套下惯性滚动与触摸滚动并存时被祖先 `nestedScrollAxes` 误导。
     */
    internal fun isActiveNestedParentV3(): Boolean {
        val trackingHelper = host.nestedChild as? TrackingNestedScrollingChildHelper
        if (trackingHelper != null) {
            return trackingHelper.getActiveParent(ViewCompat.TYPE_TOUCH) is NestedScrollingParent3
        }
        var firstNestedParent: ViewParent? = null
        var ancestor: ViewParent? = host.hostView.parent
        while (ancestor != null) {
            if (ancestor is NestedScrollingParent) {
                if (firstNestedParent == null) {
                    firstNestedParent = ancestor
                }
                if ((ancestor.nestedScrollAxes and ViewCompat.SCROLL_AXIS_VERTICAL) != 0) {
                    return ancestor is NestedScrollingParent3
                }
            }
            ancestor = ancestor.parent
        }
        return firstNestedParent is NestedScrollingParent3
    }
}
