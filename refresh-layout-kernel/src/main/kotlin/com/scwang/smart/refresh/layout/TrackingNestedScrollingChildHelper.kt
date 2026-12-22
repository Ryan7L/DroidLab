package com.scwang.smart.refresh.layout

import android.view.View
import android.view.ViewParent
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.ViewCompat
import androidx.core.view.ViewParentCompat

/**
 * [NestedScrollingChildHelper] 的内部增强子类，按滚动类型（`TYPE_TOUCH` / `TYPE_NON_TOUCH`）
 * 精确记录实际承接嵌套滚动的外层 [ViewParent]。
 *
 * 用于在不依赖反射和祖先 `nestedScrollAxes` 猜测的前提下，准确判断当前 `TYPE_TOUCH`
 * 嵌套滚动父容器是否实现了 [androidx.core.view.NestedScrollingParent3]，避免多层混合嵌套下误判消费量。
 */
internal class TrackingNestedScrollingChildHelper(
    private val host: View,
) : NestedScrollingChildHelper(host) {

    /** 当前承接 `TYPE_TOUCH` 嵌套滚动的外层父容器 */
    private var touchParent: ViewParent? = null

    /** 当前承接 `TYPE_NON_TOUCH` 嵌套滚动的外层父容器 */
    private var nonTouchParent: ViewParent? = null

    /** 调用方未传入 `consumed` 时复用的 2 元素零分配临时缓冲 */
    private var reusableConsumedBuffer: IntArray? = null

    /** 获取指定滚动类型（[ViewCompat.TYPE_TOUCH] / [ViewCompat.TYPE_NON_TOUCH]）当前绑定的外层父容器 */
    fun getActiveParent(@ViewCompat.NestedScrollType type: Int): ViewParent? = when (type) {
        ViewCompat.TYPE_TOUCH -> touchParent
        ViewCompat.TYPE_NON_TOUCH -> nonTouchParent
        else -> null
    }

    private fun setActiveParent(@ViewCompat.NestedScrollType type: Int, parent: ViewParent?) {
        when (type) {
            ViewCompat.TYPE_TOUCH -> touchParent = parent
            ViewCompat.TYPE_NON_TOUCH -> nonTouchParent = parent
        }
    }

    private fun obtainTempConsumed(): IntArray {
        val buffer = reusableConsumedBuffer ?: IntArray(2).also { reusableConsumedBuffer = it }
        buffer[0] = 0
        buffer[1] = 0
        return buffer
    }

    override fun hasNestedScrollingParent(): Boolean =
        hasNestedScrollingParent(ViewCompat.TYPE_TOUCH)

    override fun hasNestedScrollingParent(@ViewCompat.NestedScrollType type: Int): Boolean =
        getActiveParent(type) != null

    override fun startNestedScroll(@ViewCompat.ScrollAxis axes: Int): Boolean =
        startNestedScroll(axes, ViewCompat.TYPE_TOUCH)

    override fun startNestedScroll(
        @ViewCompat.ScrollAxis axes: Int,
        @ViewCompat.NestedScrollType type: Int,
    ): Boolean {
        if (hasNestedScrollingParent(type)) {
            return true
        }
        if (isNestedScrollingEnabled) {
            // 沿视图树向上寻找首个愿意承接该轴向与类型的外层父容器，同时维护其直接子 View 引用
            var currentParent: ViewParent? = host.parent
            var directChild: View = host
            while (currentParent != null) {
                if (ViewParentCompat.onStartNestedScroll(currentParent, directChild, host, axes, type)) {
                    setActiveParent(type, currentParent)
                    ViewParentCompat.onNestedScrollAccepted(currentParent, directChild, host, axes, type)
                    return true
                }
                if (currentParent is View) {
                    directChild = currentParent
                }
                currentParent = currentParent.parent
            }
        }
        return false
    }

    override fun stopNestedScroll() {
        stopNestedScroll(ViewCompat.TYPE_TOUCH)
    }

    override fun stopNestedScroll(@ViewCompat.NestedScrollType type: Int) {
        val parent = getActiveParent(type)
        if (parent != null) {
            ViewParentCompat.onStopNestedScroll(parent, host, type)
            setActiveParent(type, null)
        }
    }

    override fun dispatchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?,
    ): Boolean = dispatchNestedScrollInternal(
        dxConsumed = dxConsumed,
        dyConsumed = dyConsumed,
        dxUnconsumed = dxUnconsumed,
        dyUnconsumed = dyUnconsumed,
        offsetInWindow = offsetInWindow,
        type = ViewCompat.TYPE_TOUCH,
        consumed = null,
    )

    override fun dispatchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?,
        @ViewCompat.NestedScrollType type: Int,
    ): Boolean = dispatchNestedScrollInternal(
        dxConsumed = dxConsumed,
        dyConsumed = dyConsumed,
        dxUnconsumed = dxUnconsumed,
        dyUnconsumed = dyUnconsumed,
        offsetInWindow = offsetInWindow,
        type = type,
        consumed = null,
    )

    override fun dispatchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?,
        @ViewCompat.NestedScrollType type: Int,
        consumed: IntArray?,
    ) {
        dispatchNestedScrollInternal(
            dxConsumed = dxConsumed,
            dyConsumed = dyConsumed,
            dxUnconsumed = dxUnconsumed,
            dyUnconsumed = dyUnconsumed,
            offsetInWindow = offsetInWindow,
            type = type,
            consumed = consumed,
        )
    }

    /** 统一分发嵌套滚动并在分发前后采样窗口坐标差值写入 [offsetInWindow] */
    private fun dispatchNestedScrollInternal(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?,
        @ViewCompat.NestedScrollType type: Int,
        consumed: IntArray?,
    ): Boolean {
        if (!isNestedScrollingEnabled) {
            return false
        }
        val parent = getActiveParent(type) ?: return false

        if (dxConsumed != 0 || dyConsumed != 0 || dxUnconsumed != 0 || dyUnconsumed != 0) {
            var startX = 0
            var startY = 0
            if (offsetInWindow != null) {
                host.getLocationInWindow(offsetInWindow)
                startX = offsetInWindow[0]
                startY = offsetInWindow[1]
            }

            val targetConsumed = consumed ?: obtainTempConsumed()
            ViewParentCompat.onNestedScroll(
                parent,
                host,
                dxConsumed,
                dyConsumed,
                dxUnconsumed,
                dyUnconsumed,
                type,
                targetConsumed,
            )

            if (offsetInWindow != null) {
                host.getLocationInWindow(offsetInWindow)
                offsetInWindow[0] -= startX
                offsetInWindow[1] -= startY
            }
            return true
        } else if (offsetInWindow != null) {
            offsetInWindow[0] = 0
            offsetInWindow[1] = 0
        }
        return false
    }

    override fun dispatchNestedPreScroll(
        dx: Int,
        dy: Int,
        consumed: IntArray?,
        offsetInWindow: IntArray?,
    ): Boolean = dispatchNestedPreScroll(dx, dy, consumed, offsetInWindow, ViewCompat.TYPE_TOUCH)

    override fun dispatchNestedPreScroll(
        dx: Int,
        dy: Int,
        consumed: IntArray?,
        offsetInWindow: IntArray?,
        @ViewCompat.NestedScrollType type: Int,
    ): Boolean {
        if (!isNestedScrollingEnabled) {
            return false
        }
        val parent = getActiveParent(type) ?: return false

        if (dx != 0 || dy != 0) {
            var startX = 0
            var startY = 0
            if (offsetInWindow != null) {
                host.getLocationInWindow(offsetInWindow)
                startX = offsetInWindow[0]
                startY = offsetInWindow[1]
            }

            val targetConsumed = consumed ?: obtainTempConsumed()
            targetConsumed[0] = 0
            targetConsumed[1] = 0
            ViewParentCompat.onNestedPreScroll(parent, host, dx, dy, targetConsumed, type)

            if (offsetInWindow != null) {
                host.getLocationInWindow(offsetInWindow)
                offsetInWindow[0] -= startX
                offsetInWindow[1] -= startY
            }
            return targetConsumed[0] != 0 || targetConsumed[1] != 0
        } else if (offsetInWindow != null) {
            offsetInWindow[0] = 0
            offsetInWindow[1] = 0
        }
        return false
    }

    override fun dispatchNestedFling(velocityX: Float, velocityY: Float, consumed: Boolean): Boolean {
        // 按 NestedScrollingChild v1 协议，Fling 仅路由至 TYPE_TOUCH 绑定的父容器
        if (isNestedScrollingEnabled) {
            val parent = getActiveParent(ViewCompat.TYPE_TOUCH)
            if (parent != null) {
                return ViewParentCompat.onNestedFling(parent, host, velocityX, velocityY, consumed)
            }
        }
        return false
    }

    override fun dispatchNestedPreFling(velocityX: Float, velocityY: Float): Boolean {
        if (isNestedScrollingEnabled) {
            val parent = getActiveParent(ViewCompat.TYPE_TOUCH)
            if (parent != null) {
                return ViewParentCompat.onNestedPreFling(parent, host, velocityX, velocityY)
            }
        }
        return false
    }
}
