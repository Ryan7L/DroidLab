package com.scwang.smart.refresh.layout.internal

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.View.MeasureSpec.EXACTLY
import android.view.View.MeasureSpec.makeMeasureSpec
import android.widget.FrameLayout
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.NestedScrollingParent3
import androidx.core.view.NestedScrollingParentHelper
import androidx.core.view.ViewCompat
import androidx.test.core.app.ApplicationProvider
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.TrackingNestedScrollingChildHelper
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.constant.SpinnerStyle
import com.scwang.smart.refresh.layout.listener.ScrollBoundaryDecider
import com.scwang.smart.refresh.layout.simple.SimpleComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class RefreshInternalModulesTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun refreshTaskManager_autoLoadMoreSessionAndDetachCleanup() {
        val handler = Handler(Looper.getMainLooper())
        val manager = RefreshTaskManager { handler }
        var isLoading = true
        var triggerCount = 0

        // 非 Loading 切换不改变轮次
        manager.onStateChanged(RefreshState.None, RefreshState.PullDownToRefresh)
        assertEquals(0L, manager.loadMoreSessionId)

        // 进入 Loading 递增轮次
        manager.onStateChanged(RefreshState.None, RefreshState.Loading)
        assertEquals(1L, manager.loadMoreSessionId)

        // 连续调度两次自动加载，只保留最后一次且仅触发一次
        manager.scheduleAutoLoadMore(300L, { isLoading }) { triggerCount++ }
        assertTrue(manager.hasPendingAutoLoadMore)
        manager.scheduleAutoLoadMore(300L, { isLoading }) { triggerCount++ }

        shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
        assertEquals(1, triggerCount)
        assertFalse(manager.hasPendingAutoLoadMore)

        // 在延时到期前离开并重新进入 Loading（新轮次），旧任务不得触发
        manager.scheduleAutoLoadMore(300L, { isLoading }) { triggerCount++ }
        manager.onStateChanged(RefreshState.Loading, RefreshState.LoadFinish)
        manager.onStateChanged(RefreshState.LoadFinish, RefreshState.Loading)
        assertFalse(manager.hasPendingAutoLoadMore)
        shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
        assertEquals(1, triggerCount)

        // detach 清理所有挂起任务与 Handler 回调
        var genericRan = false
        manager.scheduleAutoLoadMore(300L, { isLoading }) { triggerCount++ }
        manager.postOrRun(200L) { genericRan = true }
        val sessionBeforeDetach = manager.loadMoreSessionId
        manager.clearPendingTasksOnDetach()

        assertFalse(manager.hasPendingAutoLoadMore)
        assertEquals(sessionBeforeDetach + 1L, manager.loadMoreSessionId)
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(1, triggerCount)
        assertFalse(genericRan)

        // delay <= 0 时同步立即执行
        var immediateRan = false
        manager.postOrRun(0L) { immediateRan = true }
        assertTrue(immediateRan)

        // 离开 Loading 且状态变为 false 时不触发
        isLoading = false
        manager.scheduleAutoLoadMore(100L, { isLoading }) { triggerCount++ }
        shadowOf(Looper.getMainLooper()).idleFor(150L, TimeUnit.MILLISECONDS)
        assertEquals(1, triggerCount)
    }

    @Test
    fun refreshTaskManager_cancelAnimatorMarksDurationZeroAndOptionalListenerRemoval() {
        val manager = RefreshTaskManager { null }
        var endDuration = -1L
        val animatorWithListener = ValueAnimator.ofInt(0, 100).apply {
            duration = 300L
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    endDuration = animation.duration
                }
            })
            start()
        }
        manager.cancelAnimator(animatorWithListener, removeListeners = false)
        assertEquals(0L, animatorWithListener.duration)
        assertEquals(0L, endDuration)

        var detachedEndCalled = false
        val detachedAnimator = ValueAnimator.ofInt(0, 100).apply {
            duration = 300L
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    detachedEndCalled = true
                }
            })
            start()
        }
        manager.cancelAnimator(detachedAnimator, removeListeners = true)
        assertEquals(0L, detachedAnimator.duration)
        assertFalse(detachedEndCalled)
    }

    private class CountingConditions(
        private val refreshEnabled: Boolean = true,
        private val loadMoreEnabled: Boolean = true,
    ) : RefreshStateMachine.ConditionProvider {
        var refreshChecks = 0
        var loadMoreChecks = 0

        override fun isRefreshEnabled(): Boolean {
            refreshChecks++
            return refreshEnabled
        }

        override fun isLoadMoreEnabled(): Boolean {
            loadMoreChecks++
            return loadMoreEnabled
        }

        fun reset() {
            refreshChecks = 0
            loadMoreChecks = 0
        }
    }

    @Test
    fun refreshStateMachine_kernelStateActionRulesMatchOriginalParity() {
        val conditions = CountingConditions(refreshEnabled = true, loadMoreEnabled = true)

        // None 分支：spinner == 0 且非 None -> NOTIFY_STATE；spinner != 0 -> ANIM_SPINNER_TO_ZERO；且不查询开关
        assertEquals(
            RefreshStateMachine.KernelStateAction.NOTIFY_STATE,
            RefreshStateMachine.resolveKernelStateAction(
                targetState = RefreshState.None,
                currentState = RefreshState.PullDownToRefresh,
                spinner = 0,
                conditions = conditions,
                footerFollowNoMoreDataActive = false,
            ),
        )
        assertEquals(
            RefreshStateMachine.KernelStateAction.ANIM_SPINNER_TO_ZERO,
            RefreshStateMachine.resolveKernelStateAction(
                targetState = RefreshState.None,
                currentState = RefreshState.PullDownToRefresh,
                spinner = 50,
                conditions = conditions,
                footerFollowNoMoreDataActive = false,
            ),
        )
        assertEquals(
            RefreshStateMachine.KernelStateAction.NO_OP,
            RefreshStateMachine.resolveKernelStateAction(
                targetState = RefreshState.None,
                currentState = RefreshState.None,
                spinner = 0,
                conditions = conditions,
                footerFollowNoMoreDataActive = false,
            ),
        )
        assertEquals(0, conditions.refreshChecks)
        assertEquals(0, conditions.loadMoreChecks)

        // PullUpToLoad 在 isFinishing 时退化为副状态，但 PullUpCanceled 不受 isFinishing 阻断；且均不查询刷新开关
        conditions.reset()
        assertEquals(
            RefreshStateMachine.KernelStateAction.SET_VICE_STATE,
            RefreshStateMachine.resolveKernelStateAction(
                targetState = RefreshState.PullUpToLoad,
                currentState = RefreshState.LoadFinish,
                spinner = -20,
                conditions = conditions,
                footerFollowNoMoreDataActive = false,
            ),
        )
        assertEquals(0, conditions.refreshChecks)
        assertEquals(1, conditions.loadMoreChecks)

        conditions.reset()
        assertEquals(
            RefreshStateMachine.KernelStateAction.NOTIFY_AND_RESET_NONE,
            RefreshStateMachine.resolveKernelStateAction(
                targetState = RefreshState.PullUpCanceled,
                currentState = RefreshState.LoadFinish,
                spinner = -20,
                conditions = conditions,
                footerFollowNoMoreDataActive = false,
            ),
        )
        assertEquals(0, conditions.refreshChecks)
        assertEquals(1, conditions.loadMoreChecks)

        // footerFollowNoMoreDataActive 生效时 PullUpToLoad 走副状态，但 LoadReleased 不受其限制
        conditions.reset()
        assertEquals(
            RefreshStateMachine.KernelStateAction.SET_VICE_STATE,
            RefreshStateMachine.resolveKernelStateAction(
                targetState = RefreshState.PullUpToLoad,
                currentState = RefreshState.None,
                spinner = -20,
                conditions = conditions,
                footerFollowNoMoreDataActive = true,
            ),
        )
        assertEquals(
            RefreshStateMachine.KernelStateAction.NOTIFY_STATE,
            RefreshStateMachine.resolveKernelStateAction(
                targetState = RefreshState.LoadReleased,
                currentState = RefreshState.None,
                spinner = -20,
                conditions = conditions,
                footerFollowNoMoreDataActive = true,
            ),
        )

        // Refreshing / Loading 直接映射进入对应方法，不查询开关
        conditions.reset()
        assertEquals(
            RefreshStateMachine.KernelStateAction.ENTER_REFRESHING,
            RefreshStateMachine.resolveKernelStateAction(
                targetState = RefreshState.Refreshing,
                currentState = RefreshState.ReleaseToRefresh,
                spinner = 120,
                conditions = conditions,
                footerFollowNoMoreDataActive = false,
            ),
        )
        assertEquals(
            RefreshStateMachine.KernelStateAction.ENTER_LOADING,
            RefreshStateMachine.resolveKernelStateAction(
                targetState = RefreshState.Loading,
                currentState = RefreshState.ReleaseToLoad,
                spinner = -120,
                conditions = conditions,
                footerFollowNoMoreDataActive = false,
            ),
        )
        assertEquals(0, conditions.refreshChecks)
        assertEquals(0, conditions.loadMoreChecks)
    }

    @Test
    fun refreshStateMachine_dragThresholdAndOverSpinnerDecisions() {
        val conditions = CountingConditions(refreshEnabled = true, loadMoreEnabled = true)

        // ReleaseToTwoLevel 时超过 headerTrigger 不覆盖为 ReleaseToRefresh
        assertNull(
            RefreshStateMachine.resolveDragStateForSpinner(
                spinner = 200,
                headerTrigger = 100f,
                footerTrigger = 100f,
                currentState = RefreshState.ReleaseToTwoLevel,
                footerNoMoreData = false,
            ),
        )
        assertEquals(
            RefreshState.ReleaseToRefresh,
            RefreshStateMachine.resolveDragStateForSpinner(
                spinner = 200,
                headerTrigger = 100f,
                footerTrigger = 100f,
                currentState = RefreshState.PullDownToRefresh,
                footerNoMoreData = false,
            ),
        )
        assertNull(
            RefreshStateMachine.resolveDragStateForSpinner(
                spinner = -150,
                headerTrigger = 100f,
                footerTrigger = 100f,
                currentState = RefreshState.None,
                footerNoMoreData = true,
            ),
        )
        assertEquals(
            RefreshState.ReleaseToLoad,
            RefreshStateMachine.resolveDragStateForSpinner(
                spinner = -150,
                headerTrigger = 100f,
                footerTrigger = 100f,
                currentState = RefreshState.PullUpToLoad,
                footerNoMoreData = false,
            ),
        )

        // overSpinner 关键分支与短路求值验证
        assertEquals(
            RefreshStateMachine.OverSpinnerAction.ANIM_TO_FLOOR_HEIGHT,
            RefreshStateMachine.resolveOverSpinnerAction(
                currentState = RefreshState.TwoLevel,
                spinner = 600,
                currentVelocity = 0,
                layoutHeight = 1000,
                headerHeight = 100,
                footerHeight = 100,
                isBeingDragged = true,
                hasReboundAnimator = false,
                conditions = conditions,
                footerFollowNoMoreDataActive = false,
            ),
        )
        assertEquals(
            RefreshStateMachine.OverSpinnerAction.FINISH_TWO_LEVEL,
            RefreshStateMachine.resolveOverSpinnerAction(
                currentState = RefreshState.TwoLevel,
                spinner = 400,
                currentVelocity = 0,
                layoutHeight = 1000,
                headerHeight = 100,
                footerHeight = 100,
                isBeingDragged = true,
                hasReboundAnimator = false,
                conditions = conditions,
                footerFollowNoMoreDataActive = false,
            ),
        )
        assertEquals(
            RefreshStateMachine.OverSpinnerAction.NO_OP,
            RefreshStateMachine.resolveOverSpinnerAction(
                currentState = RefreshState.LoadFinish,
                spinner = -80,
                currentVelocity = 0,
                layoutHeight = 1000,
                headerHeight = 100,
                footerHeight = 100,
                isBeingDragged = false,
                hasReboundAnimator = false,
                conditions = conditions,
                footerFollowNoMoreDataActive = false,
            ),
        )
        assertEquals(0, conditions.loadMoreChecks)

        assertEquals(
            RefreshStateMachine.OverSpinnerAction.ANIM_TO_NEGATIVE_FOOTER_HEIGHT,
            RefreshStateMachine.resolveOverSpinnerAction(
                currentState = RefreshState.None,
                spinner = -180,
                currentVelocity = 0,
                layoutHeight = 1000,
                headerHeight = 100,
                footerHeight = 100,
                isBeingDragged = false,
                hasReboundAnimator = false,
                conditions = conditions,
                footerFollowNoMoreDataActive = true,
            ),
        )
        assertEquals(1, conditions.loadMoreChecks)
    }

    @Test
    @Suppress("DEPRECATION")
    fun refreshLayoutGeometry_layoutAndDrawBoundsCalculations() {
        // Header 布局位置
        assertEquals(
            -80,
            RefreshLayoutGeometry.computeHeaderLayoutTop(
                topMargin = 10,
                headerInsetStart = 10,
                headerHeight = 100,
                style = SpinnerStyle.Translate,
                isPreviewMode = false,
            ),
        )
        assertEquals(
            20,
            RefreshLayoutGeometry.computeHeaderLayoutTop(
                topMargin = 10,
                headerInsetStart = 10,
                headerHeight = 100,
                style = SpinnerStyle.Translate,
                isPreviewMode = true,
            ),
        )

        // Footer 布局位置：无更多数据跟随内容 / MatchLayout / Scale
        assertEquals(
            520,
            RefreshLayoutGeometry.computeFooterLayoutTop(
                topMargin = 0,
                parentMeasuredHeight = 1000,
                footerInsetStart = 0,
                footerHeight = 100,
                spinner = 0,
                style = SpinnerStyle.Translate,
                isPreviewMode = false,
                enableLoadMoreEffective = true,
                followContentWhenNoMoreData = true,
                parentPaddingTop = 10,
                contentTopMargin = 10,
                contentMeasuredHeight = 500,
            ),
        )
        assertEquals(
            -5,
            RefreshLayoutGeometry.computeFooterLayoutTop(
                topMargin = 15,
                parentMeasuredHeight = 1000,
                footerInsetStart = 20,
                footerHeight = 100,
                spinner = 0,
                style = SpinnerStyle.MatchLayout,
                isPreviewMode = false,
                enableLoadMoreEffective = true,
                followContentWhenNoMoreData = false,
                parentPaddingTop = 0,
                contentTopMargin = 0,
                contentMeasuredHeight = 0,
            ),
        )
        assertEquals(
            940,
            RefreshLayoutGeometry.computeFooterLayoutTop(
                topMargin = 0,
                parentMeasuredHeight = 1000,
                footerInsetStart = 0,
                footerHeight = 100,
                spinner = -60,
                style = SpinnerStyle.Scale,
                isPreviewMode = false,
                enableLoadMoreEffective = true,
                followContentWhenNoMoreData = false,
                parentPaddingTop = 0,
                contentTopMargin = 0,
                contentMeasuredHeight = 0,
            ),
        )

        // drawChild 边界与裁剪判定
        assertEquals(
            180,
            RefreshLayoutGeometry.computeHeaderDrawBottom(
                contentTop = 0,
                contentPaddingTop = 0,
                childTop = -100,
                childBottom = 0,
                spinner = 180,
                style = SpinnerStyle.Translate,
                drawBackground = true,
            ),
        )
        assertEquals(
            120,
            RefreshLayoutGeometry.computeHeaderDrawBottom(
                contentTop = 0,
                contentPaddingTop = 0,
                childTop = 0,
                childBottom = 120,
                spinner = 80,
                style = SpinnerStyle.Scale,
                drawBackground = true,
            ),
        )
        assertEquals(
            920,
            RefreshLayoutGeometry.computeFooterDrawTop(
                contentBottom = 1000,
                contentPaddingBottom = 0,
                childTop = 1000,
                childBottom = 1100,
                spinner = -80,
                style = SpinnerStyle.Translate,
                drawBackground = true,
            ),
        )
        assertTrue(RefreshLayoutGeometry.shouldClipComponent(true, SpinnerStyle.FixedBehind))
        assertFalse(RefreshLayoutGeometry.shouldClipComponent(false, SpinnerStyle.FixedBehind))
        assertTrue(RefreshLayoutGeometry.shouldClipComponent(false, SpinnerStyle.Scale))
        assertFalse(RefreshLayoutGeometry.shouldClipComponent(true, SpinnerStyle.Translate))
    }

    @Test
    fun nestedScrollCoordinator_resetOnDetachCleansHelpersWithoutTriggeringOverSpinner() {
        val outerParent = object : FrameLayout(context), NestedScrollingParent3 {
            val helper = NestedScrollingParentHelper(this)
            var stoppedTouch = 0
            var stoppedNonTouch = 0

            override fun getNestedScrollAxes(): Int = helper.nestedScrollAxes
            override fun onStartNestedScroll(child: View, target: View, axes: Int, type: Int): Boolean = true
            override fun onNestedScrollAccepted(child: View, target: View, axes: Int, type: Int) {
                helper.onNestedScrollAccepted(child, target, axes, type)
            }
            override fun onStopNestedScroll(target: View, type: Int) {
                helper.onStopNestedScroll(target, type)
                if (type == ViewCompat.TYPE_TOUCH) stoppedTouch++ else stoppedNonTouch++
            }
            override fun onNestedPreScroll(target: View, dx: Int, dy: Int, consumed: IntArray, type: Int) = Unit
            override fun onNestedScroll(
                target: View,
                dxConsumed: Int,
                dyConsumed: Int,
                dxUnconsumed: Int,
                dyUnconsumed: Int,
                type: Int,
                consumed: IntArray,
            ) = Unit
            override fun onNestedScroll(
                target: View,
                dxConsumed: Int,
                dyConsumed: Int,
                dxUnconsumed: Int,
                dyUnconsumed: Int,
                type: Int,
            ) = Unit
        }
        val hostContainer = FrameLayout(context)
        val childTarget = View(context)
        hostContainer.addView(childTarget)
        outerParent.addView(hostContainer)

        val childHelper = TrackingNestedScrollingChildHelper(hostContainer).apply {
            isNestedScrollingEnabled = true
        }
        val parentHelper = NestedScrollingParentHelper(hostContainer)
        var overSpinnerCalls = 0
        var lastMovedSpinner = Float.NaN

        val host = object : NestedScrollCoordinator.Host {
            override val hostView: View = hostContainer
            override val nestedChild: NestedScrollingChildHelper = childHelper
            override val nestedParent: NestedScrollingParentHelper = parentHelper
            override val parentOffsetInWindow: IntArray = intArrayOf(7, 13)
            override val isEnabled: Boolean = true
            override val isNestedScrollingEnabled: Boolean = true
            override val enableOverScrollDrag: Boolean = true
            override val enableRefresh: Boolean = true
            override val enableLoadMore: Boolean = true
            override var footerLocked: Boolean = false
            override var totalUnconsumed: Int = 0
            override var nestedInProgress: Boolean = false
            override val spinner: Int = 120
            override val viceState: RefreshState = RefreshState.None
            override val contentView: View = childTarget
            override val scrollBoundaryDecider: ScrollBoundaryDecider? = null

            override fun interceptAnimatorOnDown() = Unit
            override fun moveSpinnerInfinitely(spinner: Float) {
                lastMovedSpinner = spinner
            }
            override fun setKernelState(state: RefreshState) = Unit
            override fun onOverSpinner() {
                overSpinnerCalls++
            }
            override fun dispatchLegacyOnNestedScroll(
                target: View,
                dxConsumed: Int,
                dyConsumed: Int,
                dxUnconsumed: Int,
                dyUnconsumed: Int,
            ) = Unit
        }

        val coordinator = NestedScrollCoordinator(host)
        coordinator.onTouchNestedScrollAccepted(childTarget, childTarget, ViewCompat.SCROLL_AXIS_VERTICAL)
        coordinator.onNonTouchNestedScrollAccepted(
            childTarget,
            childTarget,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_NON_TOUCH,
        )

        assertTrue(host.nestedInProgress)
        assertEquals(120, host.totalUnconsumed)
        assertTrue(coordinator.isActiveNestedParentV3())

        // 验证预滚动优先消费回推距离
        val preConsumed = IntArray(2)
        coordinator.onTouchNestedPreScroll(0, 50, preConsumed)
        assertEquals(50, preConsumed[1])
        assertEquals(70, host.totalUnconsumed)
        assertEquals(70f, lastMovedSpinner, 0.001f)

        // resetOnDetach 清理父子两端，递增 touchScrollSessionId，但不调用 onOverSpinner
        val sessionBeforeDetach = coordinator.touchScrollSessionId
        coordinator.resetOnDetach()
        assertEquals(sessionBeforeDetach + 1L, coordinator.touchScrollSessionId)
        assertFalse(host.nestedInProgress)
        assertEquals(0, host.totalUnconsumed)
        assertEquals(0, host.parentOffsetInWindow[0])
        assertEquals(0, host.parentOffsetInWindow[1])
        assertEquals(ViewCompat.SCROLL_AXIS_NONE, parentHelper.nestedScrollAxes)
        assertNull(childHelper.getActiveParent(ViewCompat.TYPE_TOUCH))
        assertNull(childHelper.getActiveParent(ViewCompat.TYPE_NON_TOUCH))
        assertEquals(1, outerParent.stoppedTouch)
        assertEquals(1, outerParent.stoppedNonTouch)
        assertEquals(0, overSpinnerCalls)
    }

    @Test
    fun extractedMeasureTouchAnimatorAndCompletion_workEndToEndThroughSmartRefreshLayout() {
        val layout = SmartRefreshLayout(context)
        val header = object : SimpleComponent(context, null, 0), RefreshHeader {
            var initializedHeight = 0
            override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate
            override fun onInitialized(
                kernel: com.scwang.smart.refresh.layout.api.RefreshKernel,
                height: Int,
                maxDragHeight: Int,
            ) {
                initializedHeight = height
            }
        }
        val footer = object : SimpleComponent(context, null, 0), RefreshFooter {
            override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate
            override fun setNoMoreData(noMoreData: Boolean): Boolean = true
        }
        val content = View(context)
        layout.setRefreshHeader(header, 400, 120)
        layout.setRefreshFooter(footer, 400, 100)
        layout.setRefreshContent(content)

        // 验证 RefreshMeasure 正确完成测量并触发 onInitialized
        layout.measure(makeMeasureSpec(400, EXACTLY), makeMeasureSpec(800, EXACTLY))
        layout.layout(0, 0, 400, 800)
        assertEquals(120, header.initializedHeight)
        assertEquals(400, content.measuredWidth)
        assertEquals(800, content.measuredHeight)

        // 验证 RefreshCompletionHandler.autoRefresh + closeHeaderOrFooter 取消未启动的副状态
        assertTrue(layout.autoRefresh(200))
        layout.closeHeaderOrFooter()
        shadowOf(Looper.getMainLooper()).idleFor(300L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())

        // 验证 RefreshTouchHandler 常规垂直下拉与松手流程
        val down = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 200f, 100f, 0)
        val move = MotionEvent.obtain(0L, 16L, MotionEvent.ACTION_MOVE, 200f, 260f, 0)
        val up = MotionEvent.obtain(0L, 32L, MotionEvent.ACTION_UP, 200f, 260f, 0)
        assertTrue(layout.dispatchTouchEvent(down))
        assertTrue(layout.dispatchTouchEvent(move))
        assertEquals(RefreshState.PullDownToRefresh, layout.getState())
        layout.dispatchTouchEvent(up)
        down.recycle()
        move.recycle()
        up.recycle()
        shadowOf(Looper.getMainLooper()).idleFor(500L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())
    }
}
