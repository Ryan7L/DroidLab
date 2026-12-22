package com.scwang.smart.refresh.layout

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.NestedScrollingChild
import androidx.core.view.NestedScrollingParent2
import androidx.core.view.NestedScrollingParent3
import androidx.core.view.NestedScrollingParentHelper
import androidx.core.view.ViewCompat
import androidx.core.view.ViewParentCompat
import androidx.test.core.app.ApplicationProvider
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.constant.SpinnerStyle
import com.scwang.smart.refresh.layout.kernel.R
import com.scwang.smart.refresh.layout.simple.SimpleComponent
import com.scwang.smart.refresh.layout.util.SmartUtil
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
class SmartRefreshLayoutOptimizationsTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private class TestRefreshLayout(context: Context) : SmartRefreshLayout(context) {
        val spinnerValue: Int get() = mSpinner
        val viceStateValue: RefreshState get() = mViceState
        val nestedInProgressValue: Boolean get() = mNestedInProgress
        val totalUnconsumedValue: Int get() = mTotalUnconsumed
        val isBeingDraggedValue: Boolean get() = mIsBeingDragged
        val dragDirectionValue: Char get() = mDragDirection
        val reboundAnimatorValue get() = reboundAnimator

        var headerHeightValue: Int
            get() = mHeaderHeight
            set(value) {
                mHeaderHeight = value
            }

        var footerHeightValue: Int
            get() = mFooterHeight
            set(value) {
                mFooterHeight = value
            }

        fun invokeAttach() {
            onAttachedToWindow()
        }

        fun invokeDetach() {
            onDetachedFromWindow()
        }

        fun invokeMoveSpinnerInfinitely(spinner: Float) {
            moveSpinnerInfinitely(spinner)
        }

        fun invokeSetStateRefreshing(notify: Boolean) {
            setStateRefreshing(notify)
        }

        fun invokeSetStateLoading(notify: Boolean) {
            setStateLoading(notify)
        }

        fun invokeSetStateDirectLoading(triggerLoadMoreEvent: Boolean) {
            setStateDirectLoading(triggerLoadMoreEvent)
        }
    }

    private class RecordingHeader(context: Context) : SimpleComponent(context, null, 0), RefreshHeader {
        var lastPrimaryColors: IntArray? = null

        override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate

        override fun setPrimaryColors(vararg colors: Int) {
            lastPrimaryColors = colors
        }
    }

    private class RecordingFooter(context: Context) : SimpleComponent(context, null, 0), RefreshFooter {
        var lastPrimaryColors: IntArray? = null

        override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate

        override fun setPrimaryColors(vararg colors: Int) {
            lastPrimaryColors = colors
        }

        override fun setNoMoreData(noMoreData: Boolean): Boolean = true
    }

    /**
     * 模拟外层 [NestedScrollingParent3]（如 CoordinatorLayout / NestedScrollView），
     * 用于验证 TYPE_TOUCH 与 TYPE_NON_TOUCH 嵌套滚动透传与消费分配。
     */
    private class FakeOuterNestedParent3(
        context: Context,
        private val acceptNonTouch: Boolean = true,
        private val consumeRatioDivisor: Int = 1,
    ) : FrameLayout(context), NestedScrollingParent3 {

        var startedTypes = mutableListOf<Int>()
        var preScrollTypes = mutableListOf<Int>()
        var nestedScrollTypes = mutableListOf<Int>()
        var stoppedTypes = mutableListOf<Int>()
        var lastUnconsumedDy: Int = 0

        override fun onStartNestedScroll(child: View, target: View, axes: Int, type: Int): Boolean {
            if ((axes and ViewCompat.SCROLL_AXIS_VERTICAL) == 0) return false
            if (type == ViewCompat.TYPE_NON_TOUCH && !acceptNonTouch) return false
            startedTypes.add(type)
            return true
        }

        override fun onNestedScrollAccepted(child: View, target: View, axes: Int, type: Int) = Unit

        override fun onStopNestedScroll(target: View, type: Int) {
            stoppedTypes.add(type)
        }

        override fun onNestedPreScroll(target: View, dx: Int, dy: Int, consumed: IntArray, type: Int) {
            preScrollTypes.add(type)
        }

        override fun onNestedScroll(
            target: View,
            dxConsumed: Int,
            dyConsumed: Int,
            dxUnconsumed: Int,
            dyUnconsumed: Int,
            type: Int,
            consumed: IntArray,
        ) {
            nestedScrollTypes.add(type)
            lastUnconsumedDy = dyUnconsumed
            if (consumeRatioDivisor > 0) {
                consumed[1] += dyUnconsumed / consumeRatioDivisor
            }
        }

        override fun onNestedScroll(
            target: View,
            dxConsumed: Int,
            dyConsumed: Int,
            dxUnconsumed: Int,
            dyUnconsumed: Int,
            type: Int,
        ) = Unit
    }

    /**
     * 模拟旧版仅实现 [NestedScrollingParent2] 的外层容器：接受垂直触摸滚动但不实际移动窗口。
     */
    private class FakeOuterNestedParent2(context: Context) : FrameLayout(context), NestedScrollingParent2 {
        private val parentHelper = NestedScrollingParentHelper(this)
        var nestedScrollCalls = 0

        override fun getNestedScrollAxes(): Int = parentHelper.nestedScrollAxes

        override fun onStartNestedScroll(child: View, target: View, axes: Int, type: Int): Boolean =
            type == ViewCompat.TYPE_TOUCH && (axes and ViewCompat.SCROLL_AXIS_VERTICAL) != 0

        override fun onNestedScrollAccepted(child: View, target: View, axes: Int, type: Int) {
            parentHelper.onNestedScrollAccepted(child, target, axes, type)
        }

        override fun onStopNestedScroll(target: View, type: Int) {
            parentHelper.onStopNestedScroll(target, type)
        }

        override fun onNestedPreScroll(target: View, dx: Int, dy: Int, consumed: IntArray, type: Int) = Unit

        override fun onNestedScroll(
            target: View,
            dxConsumed: Int,
            dyConsumed: Int,
            dxUnconsumed: Int,
            dyUnconsumed: Int,
            type: Int,
        ) {
            nestedScrollCalls++
        }
    }

    /**
     * 模拟旧版业务子类：仅覆写 3 参 `onStartNestedScroll` 与 5 参 `onNestedScroll`。
     */
    private class LegacyOverrideRefreshLayout(
        context: Context,
        private val allowStart: Boolean = false,
        private val interceptNestedScroll: Boolean = false,
    ) : SmartRefreshLayout(context) {
        var legacyStartCalls = 0
        var legacyNestedScrollCalls = 0

        override fun onStartNestedScroll(child: View, target: View, nestedScrollAxes: Int): Boolean {
            legacyStartCalls++
            return if (allowStart) super.onStartNestedScroll(child, target, nestedScrollAxes) else false
        }

        override fun onNestedScroll(
            target: View,
            dxConsumed: Int,
            dyConsumed: Int,
            dxUnconsumed: Int,
            dyUnconsumed: Int,
        ) {
            legacyNestedScrollCalls++
            if (!interceptNestedScroll) {
                super.onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed)
            }
        }
    }

    private fun createAttachedLayout(): TestRefreshLayout {
        val layout = TestRefreshLayout(context)
        layout.setRefreshHeader(RecordingHeader(context))
        layout.setRefreshFooter(RecordingFooter(context))
        layout.setRefreshContent(FrameLayout(context))
        layout.headerHeightValue = 100
        layout.footerHeightValue = 100
        layout.invokeAttach()
        return layout
    }

    @Test
    fun physics_formulasMatchOriginalJavaCalculations() {
        assertEquals(250f, SmartRefreshPhysics.resolveHeightByRate(100, 2.5f), 0.001f)
        assertEquals(180f, SmartRefreshPhysics.resolveHeightByRate(100, 180f), 0.001f)

        val expected = min(250.0 * (1.0 - 100.0.pow(-120.0 / 960.0)), 120.0)
        assertEquals(expected, SmartRefreshPhysics.calculateDampedDistance(120.0, 250.0, 960.0), 1e-9)
        // viewportHeight == 0 时保护为 1.0，不出现 NaN / Infinity
        val safeValue = SmartRefreshPhysics.calculateDampedDistance(50.0, 200.0, 0.0)
        assertFalse(safeValue.isNaN())
        assertTrue(safeValue >= 0.0)

        assertEquals(60, SmartRefreshPhysics.calculateRefreshingDragSpinner(60f, 100, 2.5f, 0.5f, 1920, 1920))
        assertTrue(SmartRefreshPhysics.calculateRefreshingDragSpinner(240f, 100, 2.5f, 0.5f, 1920, 1920) > 100)

        assertEquals(-60, SmartRefreshPhysics.calculateLoadingDragSpinner(-60f, 100, 2.5f, 0.5f, 1920, 1920))
        assertTrue(SmartRefreshPhysics.calculateLoadingDragSpinner(-240f, 100, 2.5f, 0.5f, 1920, 1920) < -100)

        assertTrue(SmartRefreshPhysics.calculatePullDownSpinner(200f, 100, 2.5f, 0.5f, 1920, 1920) > 0)
        assertTrue(SmartRefreshPhysics.calculatePullUpSpinner(-200f, 100, 2.5f, 0.5f, 1920, 1920) < 0)

        assertTrue(
            SmartRefreshPhysics.canFlingReachTarget(
                spinner = 120,
                initialVelocity = -4000f,
                damping = 0.98f,
                frameDelay = 10,
                isOpening = false,
                isRefreshing = false,
                headerHeight = 100,
                footerHeight = 100,
            ),
        )
        assertFalse(
            SmartRefreshPhysics.canFlingReachTarget(
                spinner = 120,
                initialVelocity = -50f,
                damping = 0.98f,
                frameDelay = 10,
                isOpening = false,
                isRefreshing = false,
                headerHeight = 100,
                footerHeight = 100,
            ),
        )

        assertEquals(300, SmartRefreshPhysics.calculateBounceReboundDuration(5))
        assertEquals(1000, SmartRefreshPhysics.calculateBounceReboundDuration(10_000))
    }

    @Test
    fun nestedScrollingParent3_touchScrollPullsAndReportsConsumed() {
        val layout = createAttachedLayout()
        val content = layout.getChildAt(0)

        assertTrue(layout.onStartNestedScroll(content, content, ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH))
        layout.onNestedScrollAccepted(content, content, ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH)
        assertTrue(layout.nestedInProgressValue)

        val consumed = IntArray(2)
        layout.onNestedScroll(
            target = content,
            dxConsumed = 0,
            dyConsumed = 0,
            dxUnconsumed = 0,
            dyUnconsumed = -120,
            type = ViewCompat.TYPE_TOUCH,
            consumed = consumed,
        )

        assertTrue(layout.spinnerValue > 0)
        assertEquals(-120, consumed[1])
        assertEquals(RefreshState.PullDownToRefresh, layout.getState())

        // 回推时优先由 onNestedPreScroll 消费
        val preConsumed = IntArray(2)
        layout.onNestedPreScroll(content, 0, 50, preConsumed, ViewCompat.TYPE_TOUCH)
        assertEquals(50, preConsumed[1])
        assertEquals(70, layout.totalUnconsumedValue)

        layout.onStopNestedScroll(content, ViewCompat.TYPE_TOUCH)
        assertFalse(layout.nestedInProgressValue)
        assertEquals(0, layout.totalUnconsumedValue)
    }

    @Test
    fun nestedScrollingParent3_nonTouchDoesNotHijackWithoutOuterParent() {
        val layout = createAttachedLayout()
        val content = layout.getChildAt(0)

        assertFalse(
            layout.onStartNestedScroll(
                content,
                content,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_NON_TOUCH,
            ),
        )
        assertFalse(layout.nestedInProgressValue)
        assertEquals(0, layout.spinnerValue)
    }

    @Test
    fun nestedScrollingParent3_relaysNonTouchToOuterParentWithoutTouchingSpinner() {
        val outer = FakeOuterNestedParent3(context, acceptNonTouch = true, consumeRatioDivisor = 1)
        val layout = createAttachedLayout()
        outer.addView(layout)
        val content = layout.getChildAt(0)

        assertTrue(
            layout.onStartNestedScroll(
                content,
                content,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_NON_TOUCH,
            ),
        )
        layout.onNestedScrollAccepted(content, content, ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_NON_TOUCH)
        // TYPE_NON_TOUCH 不应置位本层触摸拖拽状态
        assertFalse(layout.nestedInProgressValue)

        val preConsumed = IntArray(2)
        layout.onNestedPreScroll(content, 0, -40, preConsumed, ViewCompat.TYPE_NON_TOUCH)

        val consumed = IntArray(2)
        layout.onNestedScroll(content, 0, 0, 0, -80, ViewCompat.TYPE_NON_TOUCH, consumed)
        layout.onStopNestedScroll(content, ViewCompat.TYPE_NON_TOUCH)

        assertEquals(0, layout.spinnerValue)
        assertEquals(-80, consumed[1])
        assertTrue(outer.startedTypes.contains(ViewCompat.TYPE_NON_TOUCH))
        assertTrue(outer.preScrollTypes.contains(ViewCompat.TYPE_NON_TOUCH))
        assertTrue(outer.nestedScrollTypes.contains(ViewCompat.TYPE_NON_TOUCH))
        assertTrue(outer.stoppedTypes.contains(ViewCompat.TYPE_NON_TOUCH))
    }

    @Test
    fun nestedScrollingParent3_touchSplitsUnconsumedBetweenOuterParentAndSelf() {
        // 外层消费一半（divisor = 2），剩余一半由 SmartRefreshLayout 消费并拉出 Header
        val outer = FakeOuterNestedParent3(context, acceptNonTouch = true, consumeRatioDivisor = 2)
        val layout = createAttachedLayout()
        outer.addView(layout)
        val content = layout.getChildAt(0)

        assertTrue(layout.onStartNestedScroll(content, content, ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH))
        layout.onNestedScrollAccepted(content, content, ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH)

        val consumed = IntArray(2)
        layout.onNestedScroll(content, 0, 0, 0, -100, ViewCompat.TYPE_TOUCH, consumed)

        // 外层消费 -50，本层消费剩余 -50，总计 -100
        assertEquals(-100, consumed[1])
        assertEquals(50, layout.totalUnconsumedValue)
        assertTrue(layout.spinnerValue > 0)

        layout.onStopNestedScroll(content, ViewCompat.TYPE_TOUCH)
    }

    @Test
    fun primaryColorsAndParityConstraints_preservedAfterCleanup() {
        val layout = TestRefreshLayout(context)
        val header = RecordingHeader(context)
        val footer = RecordingFooter(context)
        layout.setRefreshHeader(header)
        layout.setRefreshFooter(footer)
        layout.setRefreshContent(FrameLayout(context))
        layout.invokeAttach()

        // SmartRefreshLayout 不实现 NestedScrollingChild，以保持 SmartUtil.isScrollableView 语义一致
        assertFalse(NestedScrollingChild::class.java.isInstance(layout))
        assertFalse(SmartUtil.isScrollableView(layout))
        assertTrue(SmartUtil.isContentView(layout))

        layout.setPrimaryColors(0xFF112233.toInt(), 0xFF445566.toInt())
        assertArrayEquals(intArrayOf(0xFF112233.toInt(), 0xFF445566.toInt()), header.lastPrimaryColors)
        assertArrayEquals(intArrayOf(0xFF112233.toInt(), 0xFF445566.toInt()), footer.lastPrimaryColors)

        // 极端下拉不再触发历史彩蛋 Toast 或写入 srl_tag
        layout.invokeMoveSpinnerInfinitely(100_000f)
        assertNull(layout.getTag(R.id.srl_tag))
    }

    @Test
    fun nestedScrollingParent2_outerNoOpParentDoesNotSwallowPullDownOrPullUp() {
        val outer = FakeOuterNestedParent2(context)
        val layout = createAttachedLayout()
        outer.addView(layout)
        val content = layout.getChildAt(0)

        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                layout,
                content,
                content,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            layout,
            content,
            content,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_TOUCH,
        )

        // 外层 Parent2 接受滚动但未移动，下拉 -100px 应正常拉出 Header 且 consumed 不重复累加
        val pullDownConsumed = IntArray(2)
        ViewParentCompat.onNestedScroll(layout, content, 0, 0, 0, -100, ViewCompat.TYPE_TOUCH, pullDownConsumed)
        assertEquals(1, outer.nestedScrollCalls)
        assertEquals(RefreshState.PullDownToRefresh, layout.getState())
        assertTrue(layout.spinnerValue > 0)
        assertEquals(-100, pullDownConsumed[1])

        ViewParentCompat.onStopNestedScroll(layout, content, ViewCompat.TYPE_TOUCH)
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)

        // 反方向上拉 +100px 也应正常拉出 Footer 且 consumed 精确为 +100（关闭自动加载以验证 PullUpToLoad 状态）
        layout.setEnableAutoLoadMore(false)
        ViewParentCompat.onStartNestedScroll(layout, content, content, ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH)
        ViewParentCompat.onNestedScrollAccepted(layout, content, content, ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH)
        val pullUpConsumed = IntArray(2)
        ViewParentCompat.onNestedScroll(layout, content, 0, 0, 0, 100, ViewCompat.TYPE_TOUCH, pullUpConsumed)
        assertEquals(RefreshState.PullUpToLoad, layout.getState())
        assertTrue(layout.spinnerValue < 0)
        assertEquals(100, pullUpConsumed[1])

        ViewParentCompat.onStopNestedScroll(layout, content, ViewCompat.TYPE_TOUCH)
    }

    @Test
    fun nestedScrollingParent3_outerFullConsumePreventsHeaderPull() {
        val outer = FakeOuterNestedParent3(context, acceptNonTouch = true, consumeRatioDivisor = 1)
        val layout = createAttachedLayout()
        outer.addView(layout)
        val content = layout.getChildAt(0)

        assertTrue(layout.onStartNestedScroll(content, content, ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH))
        layout.onNestedScrollAccepted(content, content, ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH)

        val consumed = IntArray(2)
        layout.onNestedScroll(content, 0, 0, 0, -100, ViewCompat.TYPE_TOUCH, consumed)

        assertEquals(-100, consumed[1])
        assertEquals(0, layout.spinnerValue)
        assertEquals(RefreshState.None, layout.getState())

        layout.onStopNestedScroll(content, ViewCompat.TYPE_TOUCH)
    }

    @Test
    fun legacySubclassOverrides_stillInvokedThroughViewParentCompatTypeTouch() {
        // 1. 仅覆写 3 参 onStartNestedScroll 并返回 false：必须被调用 1 次并拒绝滚动
        val rejectLayout = LegacyOverrideRefreshLayout(context, allowStart = false)
        val content1 = FrameLayout(context)
        rejectLayout.setRefreshContent(content1)

        val accepted = ViewParentCompat.onStartNestedScroll(
            rejectLayout,
            content1,
            content1,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_TOUCH,
        )
        assertFalse(accepted)
        assertEquals(1, rejectLayout.legacyStartCalls)

        // 2. 覆写 5 参 onNestedScroll 并调用 super：既调用子类入口，又正确回传 v3 consumed
        val passThroughLayout = LegacyOverrideRefreshLayout(context, allowStart = true, interceptNestedScroll = false)
        passThroughLayout.setRefreshHeader(RecordingHeader(context))
        passThroughLayout.setRefreshFooter(RecordingFooter(context))
        val content2 = FrameLayout(context)
        passThroughLayout.setRefreshContent(content2)
        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                passThroughLayout,
                content2,
                content2,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            passThroughLayout,
            content2,
            content2,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_TOUCH,
        )
        val consumed = IntArray(2)
        ViewParentCompat.onNestedScroll(passThroughLayout, content2, 0, 0, 0, -80, ViewCompat.TYPE_TOUCH, consumed)
        assertEquals(1, passThroughLayout.legacyNestedScrollCalls)
        assertEquals(-80, consumed[1])
        ViewParentCompat.onStopNestedScroll(passThroughLayout, content2, ViewCompat.TYPE_TOUCH)
    }

    @Test
    fun consecutiveAutoLoadMore_cancelsStaleDelayedCallbackFromPreviousRound() {
        val layout = createAttachedLayout()
        var loadMoreCount = 0
        layout.setEnableAutoLoadMore(true)
        layout.setOnLoadMoreListener { loadMoreCount++ }

        // 第一轮自动加载：安排 500ms 后回调 onLoadMore
        layout.setReboundDuration(500)
        layout.invokeMoveSpinnerInfinitely(-50f)
        assertEquals(RefreshState.Loading, layout.getState())
        assertEquals(0, loadMoreCount)

        // 缩短回弹并立即结束第一轮，推进 150ms 回到 None（早于第一轮 500ms 延时）
        layout.setReboundDuration(30)
        layout.finishLoadMore(0)
        shadowOf(Looper.getMainLooper()).idleFor(150, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())
        assertEquals(0, loadMoreCount)

        // 启动第二轮自动加载（500ms 延时）
        layout.setReboundDuration(500)
        layout.invokeMoveSpinnerInfinitely(-50f)
        assertEquals(RefreshState.Loading, layout.getState())

        // 推进 600ms：覆盖第一轮剩余 350ms 与第二轮 500ms，总计只能触发 1 次 onLoadMore
        shadowOf(Looper.getMainLooper()).idleFor(600, TimeUnit.MILLISECONDS)
        assertEquals(1, loadMoreCount)
    }

    @Test
    fun defaultRefreshCreators_acceptNullToReset() {
        try {
            SmartRefreshLayout.setDefaultRefreshHeaderCreator { ctx, _ -> RecordingHeader(ctx) }
            SmartRefreshLayout.setDefaultRefreshFooterCreator { ctx, _ -> RecordingFooter(ctx) }
            SmartRefreshLayout.setDefaultRefreshInitializer { _, _ -> }

            // 兼容原版 Java 传入 null 清空全局默认配置
            SmartRefreshLayout.setDefaultRefreshHeaderCreator(null)
            SmartRefreshLayout.setDefaultRefreshFooterCreator(null)
            SmartRefreshLayout.setDefaultRefreshInitializer(null)
        } finally {
            SmartRefreshLayout.setDefaultRefreshHeaderCreator(null)
            SmartRefreshLayout.setDefaultRefreshFooterCreator(null)
            SmartRefreshLayout.setDefaultRefreshInitializer(null)
        }
    }

    @Test
    fun multiLayerMixedNestedScroll_concurrentNonTouchDoesNotCorruptTouchParentDetection() {
        // 场景 A：外层 Parent2（仅接受 TOUCH 且不消费） -> 内层 Parent3（仅接受 NON_TOUCH） -> SmartRefreshLayout
        val outerParent2 = FakeOuterNestedParent2(context)
        val innerNonTouchParent3 = object : FrameLayout(context), NestedScrollingParent3 {
            private val helper = NestedScrollingParentHelper(this)
            override fun getNestedScrollAxes(): Int = helper.nestedScrollAxes
            override fun onStartNestedScroll(child: View, target: View, axes: Int, type: Int): Boolean =
                type == ViewCompat.TYPE_NON_TOUCH && (axes and ViewCompat.SCROLL_AXIS_VERTICAL) != 0
            override fun onNestedScrollAccepted(child: View, target: View, axes: Int, type: Int) {
                helper.onNestedScrollAccepted(child, target, axes, type)
            }
            override fun onStopNestedScroll(target: View, type: Int) {
                helper.onStopNestedScroll(target, type)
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
        val layoutA = createAttachedLayout()
        innerNonTouchParent3.addView(layoutA)
        outerParent2.addView(innerNonTouchParent3)
        val contentA = layoutA.getChildAt(0)

        // 先启动并保持内层 Parent3 的非触摸滚动（使其 nestedScrollAxes != 0）
        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                layoutA,
                contentA,
                contentA,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_NON_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            layoutA,
            contentA,
            contentA,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_NON_TOUCH,
        )

        // 再启动触摸滚动（实际由外层 Parent2 接管），下拉 -100px 必须正常拉出 Header
        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                layoutA,
                contentA,
                contentA,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            layoutA,
            contentA,
            contentA,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_TOUCH,
        )
        val consumedA = IntArray(2)
        ViewParentCompat.onNestedScroll(layoutA, contentA, 0, 0, 0, -100, ViewCompat.TYPE_TOUCH, consumedA)
        assertTrue(layoutA.spinnerValue > 0)
        assertEquals(RefreshState.PullDownToRefresh, layoutA.getState())
        assertEquals(-100, consumedA[1])
        ViewParentCompat.onStopNestedScroll(layoutA, contentA, ViewCompat.TYPE_TOUCH)
        ViewParentCompat.onStopNestedScroll(layoutA, contentA, ViewCompat.TYPE_NON_TOUCH)

        // 场景 B：外层 Parent3（仅接受 TOUCH 且全消费） -> 内层 Parent2（仅接受 NON_TOUCH） -> SmartRefreshLayout
        val outerTouchFullConsumeParent3 = object : FrameLayout(context), NestedScrollingParent3 {
            private val helper = NestedScrollingParentHelper(this)
            override fun getNestedScrollAxes(): Int = helper.nestedScrollAxes
            override fun onStartNestedScroll(child: View, target: View, axes: Int, type: Int): Boolean =
                type == ViewCompat.TYPE_TOUCH && (axes and ViewCompat.SCROLL_AXIS_VERTICAL) != 0
            override fun onNestedScrollAccepted(child: View, target: View, axes: Int, type: Int) {
                helper.onNestedScrollAccepted(child, target, axes, type)
            }
            override fun onStopNestedScroll(target: View, type: Int) {
                helper.onStopNestedScroll(target, type)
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
            ) {
                consumed[1] += dyUnconsumed
            }
            override fun onNestedScroll(
                target: View,
                dxConsumed: Int,
                dyConsumed: Int,
                dxUnconsumed: Int,
                dyUnconsumed: Int,
                type: Int,
            ) = Unit
        }
        val innerNonTouchParent2 = object : FrameLayout(context), NestedScrollingParent2 {
            private val helper = NestedScrollingParentHelper(this)
            override fun getNestedScrollAxes(): Int = helper.nestedScrollAxes
            override fun onStartNestedScroll(child: View, target: View, axes: Int, type: Int): Boolean =
                type == ViewCompat.TYPE_NON_TOUCH && (axes and ViewCompat.SCROLL_AXIS_VERTICAL) != 0
            override fun onNestedScrollAccepted(child: View, target: View, axes: Int, type: Int) {
                helper.onNestedScrollAccepted(child, target, axes, type)
            }
            override fun onStopNestedScroll(target: View, type: Int) {
                helper.onStopNestedScroll(target, type)
            }
            override fun onNestedPreScroll(target: View, dx: Int, dy: Int, consumed: IntArray, type: Int) = Unit
            override fun onNestedScroll(
                target: View,
                dxConsumed: Int,
                dyConsumed: Int,
                dxUnconsumed: Int,
                dyUnconsumed: Int,
                type: Int,
            ) = Unit
        }
        val layoutB = createAttachedLayout()
        innerNonTouchParent2.addView(layoutB)
        outerTouchFullConsumeParent3.addView(innerNonTouchParent2)
        val contentB = layoutB.getChildAt(0)

        // 先启动并保持内层 Parent2 的非触摸滚动
        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                layoutB,
                contentB,
                contentB,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_NON_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            layoutB,
            contentB,
            contentB,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_NON_TOUCH,
        )

        // 再启动触摸滚动（实际由外层 Parent3 接管并全消费），本层必须保持 0 位移与 None
        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                layoutB,
                contentB,
                contentB,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            layoutB,
            contentB,
            contentB,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_TOUCH,
        )
        val consumedB = IntArray(2)
        ViewParentCompat.onNestedScroll(layoutB, contentB, 0, 0, 0, -100, ViewCompat.TYPE_TOUCH, consumedB)
        assertEquals(0, layoutB.spinnerValue)
        assertEquals(RefreshState.None, layoutB.getState())
        assertEquals(-100, consumedB[1])
        ViewParentCompat.onStopNestedScroll(layoutB, contentB, ViewCompat.TYPE_TOUCH)
        ViewParentCompat.onStopNestedScroll(layoutB, contentB, ViewCompat.TYPE_NON_TOUCH)
    }

    @Test
    fun detachDuringActiveNestedScroll_clearsParentBindingsAndRoutesNewScrollToNewParent() {
        class RecordingNestedParent3(context: Context) : FrameLayout(context), NestedScrollingParent3 {
            private val helper = NestedScrollingParentHelper(this)
            var startTouchCount = 0
            var startNonTouchCount = 0
            var nestedScrollTouchCount = 0
            var nestedScrollNonTouchCount = 0
            var stopTouchCount = 0
            var stopNonTouchCount = 0

            override fun getNestedScrollAxes(): Int = helper.nestedScrollAxes

            override fun onStartNestedScroll(child: View, target: View, axes: Int, type: Int): Boolean {
                if ((axes and ViewCompat.SCROLL_AXIS_VERTICAL) == 0) return false
                if (type == ViewCompat.TYPE_TOUCH) startTouchCount++ else startNonTouchCount++
                return true
            }

            override fun onNestedScrollAccepted(child: View, target: View, axes: Int, type: Int) {
                helper.onNestedScrollAccepted(child, target, axes, type)
            }

            override fun onStopNestedScroll(target: View, type: Int) {
                helper.onStopNestedScroll(target, type)
                if (type == ViewCompat.TYPE_TOUCH) stopTouchCount++ else stopNonTouchCount++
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
            ) {
                if (type == ViewCompat.TYPE_TOUCH) nestedScrollTouchCount++ else nestedScrollNonTouchCount++
            }

            override fun onNestedScroll(
                target: View,
                dxConsumed: Int,
                dyConsumed: Int,
                dxUnconsumed: Int,
                dyUnconsumed: Int,
                type: Int,
            ) {
                if (type == ViewCompat.TYPE_TOUCH) nestedScrollTouchCount++ else nestedScrollNonTouchCount++
            }
        }

        val parentA = RecordingNestedParent3(context)
        val parentB = RecordingNestedParent3(context)
        val layout = createAttachedLayout()
        var refreshCount = 0
        layout.setOnRefreshListener { refreshCount++ }
        parentA.addView(layout)
        val content = layout.getChildAt(0)

        // 同时开启 TYPE_TOUCH 与 TYPE_NON_TOUCH 嵌套滚动，并将下拉拉到超过触发阈值（ReleaseToRefresh）
        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                layout,
                content,
                content,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            layout,
            content,
            content,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_TOUCH,
        )
        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                layout,
                content,
                content,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_NON_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            layout,
            content,
            content,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_NON_TOUCH,
        )
        ViewParentCompat.onNestedScroll(layout, content, 0, 0, 0, -400, ViewCompat.TYPE_TOUCH, IntArray(2))
        ViewParentCompat.onNestedScroll(layout, content, 0, 0, 0, -80, ViewCompat.TYPE_NON_TOUCH, IntArray(2))

        assertEquals(RefreshState.ReleaseToRefresh, layout.getState())
        assertTrue(layout.nestedInProgressValue)
        assertTrue(layout.totalUnconsumedValue != 0)
        assertEquals(ViewCompat.SCROLL_AXIS_VERTICAL, layout.nestedScrollAxes)
        assertEquals(1, parentA.nestedScrollTouchCount)
        assertEquals(1, parentA.nestedScrollNonTouchCount)

        // 跳过 onStopNestedScroll，直接移除并脱离窗口
        parentA.removeView(layout)
        layout.invokeDetach()

        // 脱离窗口不得误触发刷新，且父子两端嵌套滚动状态与计数必须彻底复位
        assertEquals(0, refreshCount)
        assertEquals(RefreshState.None, layout.getState())
        assertEquals(0, layout.spinnerValue)
        assertFalse(layout.nestedInProgressValue)
        assertEquals(0, layout.totalUnconsumedValue)
        assertEquals(ViewCompat.SCROLL_AXIS_NONE, layout.nestedScrollAxes)
        assertEquals(1, parentA.stopTouchCount)
        assertEquals(1, parentA.stopNonTouchCount)
        assertEquals(ViewCompat.SCROLL_AXIS_NONE, parentA.nestedScrollAxes)

        // 重新挂载到新父容器 parentB 后，新的触摸与非触摸嵌套滚动应全部派发到 parentB，绝不再派发给 parentA
        parentB.addView(layout)
        layout.invokeAttach()
        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                layout,
                content,
                content,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            layout,
            content,
            content,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_TOUCH,
        )
        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                layout,
                content,
                content,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_NON_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            layout,
            content,
            content,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_NON_TOUCH,
        )
        ViewParentCompat.onNestedScroll(layout, content, 0, 0, 0, -100, ViewCompat.TYPE_TOUCH, IntArray(2))
        ViewParentCompat.onNestedScroll(layout, content, 0, 0, 0, -50, ViewCompat.TYPE_NON_TOUCH, IntArray(2))

        // parentA 计数维持 detach 前的 1 次，没有收到任何新事件
        assertEquals(1, parentA.startTouchCount)
        assertEquals(1, parentA.startNonTouchCount)
        assertEquals(1, parentA.nestedScrollTouchCount)
        assertEquals(1, parentA.nestedScrollNonTouchCount)

        // parentB 正确收到新的 TOUCH 与 NON_TOUCH 事件
        assertEquals(1, parentB.startTouchCount)
        assertEquals(1, parentB.startNonTouchCount)
        assertEquals(1, parentB.nestedScrollTouchCount)
        assertEquals(1, parentB.nestedScrollNonTouchCount)

        ViewParentCompat.onStopNestedScroll(layout, content, ViewCompat.TYPE_TOUCH)
        ViewParentCompat.onStopNestedScroll(layout, content, ViewCompat.TYPE_NON_TOUCH)
    }

    @Test
    fun detachInsidePullUpStateChangedCallback_doesNotAdvanceSpinnerOrTriggerAutoLoadMore() {
        val parentA = FrameLayout(context)
        val layout = createAttachedLayout()
        layout.setEnableAutoLoadMore(true)
        layout.setReboundDuration(80)
        parentA.addView(layout)
        val content = layout.getChildAt(0)

        var loadMoreCount = 0
        layout.setOnLoadMoreListener { loadMoreCount++ }
        layout.setOnMultiListener(
            object : com.scwang.smart.refresh.layout.simple.SimpleMultiListener() {
                override fun onStateChanged(
                    refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout,
                    oldState: RefreshState,
                    newState: RefreshState,
                ) {
                    if (newState === RefreshState.PullUpToLoad) {
                        parentA.removeView(layout)
                        layout.invokeDetach()
                    }
                }
            },
        )

        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                layout,
                content,
                content,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            layout,
            content,
            content,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_TOUCH,
        )
        val consumed = IntArray(2)
        ViewParentCompat.onNestedScroll(layout, content, 0, 0, 0, 100, ViewCompat.TYPE_TOUCH, consumed)

        // 移除后必须立即维持 None / 0px / 未进行中，不得被旧滚动继续推进
        assertEquals(RefreshState.None, layout.getState())
        assertEquals(0, layout.spinnerValue)
        assertEquals(0, layout.totalUnconsumedValue)
        assertFalse(layout.nestedInProgressValue)
        assertEquals(0, loadMoreCount)

        // 推进 500ms 后仍不得触发未挂载时的自动加载
        shadowOf(Looper.getMainLooper()).idleFor(500L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())
        assertEquals(0, layout.spinnerValue)
        assertEquals(0, loadMoreCount)
    }

    @Test
    fun detachAndReattachInsideStateChangedCallback_invalidatesOldScrollAndAllowsNewParentScroll() {
        val parentA = FakeOuterNestedParent3(context, acceptNonTouch = true, consumeRatioDivisor = 2)
        val parentB = FakeOuterNestedParent3(context, acceptNonTouch = true, consumeRatioDivisor = 2)
        val layout = createAttachedLayout()
        parentA.addView(layout)
        val content = layout.getChildAt(0)

        var movedToNewParent = false
        layout.setOnMultiListener(
            object : com.scwang.smart.refresh.layout.simple.SimpleMultiListener() {
                override fun onStateChanged(
                    refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout,
                    oldState: RefreshState,
                    newState: RefreshState,
                ) {
                    if (!movedToNewParent && newState === RefreshState.PullDownToRefresh) {
                        movedToNewParent = true
                        parentA.removeView(layout)
                        layout.invokeDetach()
                        parentB.addView(layout)
                        layout.invokeAttach()
                    }
                }
            },
        )

        // 在 parentA 中发起下拉：onStateChanged 同步完成移除并重挂载到 parentB
        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                layout,
                content,
                content,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            layout,
            content,
            content,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_TOUCH,
        )
        ViewParentCompat.onNestedScroll(layout, content, 0, 0, 0, -100, ViewCompat.TYPE_TOUCH, IntArray(2))

        // 即使已同步重挂载，旧滚动轮次已作废，位移与状态必须保持归零
        assertTrue(movedToNewParent)
        assertEquals(RefreshState.None, layout.getState())
        assertEquals(0, layout.spinnerValue)
        assertEquals(0, layout.totalUnconsumedValue)
        assertFalse(layout.nestedInProgressValue)

        // 在新父容器 parentB 中发起全新一轮嵌套滚动，应正常工作并派发给 parentB
        val parentANestedCountBefore = parentA.nestedScrollTypes.size
        assertTrue(
            ViewParentCompat.onStartNestedScroll(
                layout,
                content,
                content,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_TOUCH,
            ),
        )
        ViewParentCompat.onNestedScrollAccepted(
            layout,
            content,
            content,
            ViewCompat.SCROLL_AXIS_VERTICAL,
            ViewCompat.TYPE_TOUCH,
        )
        ViewParentCompat.onNestedScroll(layout, content, 0, 0, 0, -100, ViewCompat.TYPE_TOUCH, IntArray(2))
        assertEquals(parentANestedCountBefore, parentA.nestedScrollTypes.size)
        assertEquals(listOf(ViewCompat.TYPE_TOUCH), parentB.nestedScrollTypes)
        assertEquals(-100, parentB.lastUnconsumedDy)
        assertTrue(layout.spinnerValue > 0)
        assertEquals(RefreshState.PullDownToRefresh, layout.getState())
        ViewParentCompat.onStopNestedScroll(layout, content, ViewCompat.TYPE_TOUCH)
    }

    @Test
    fun stateMachineShortCircuit_preservesExactIsEnableRefreshOrLoadMoreCallCounts() {
        val calls = mutableListOf<Boolean>()
        val layout = object : SmartRefreshLayout(context) {
            override fun isEnableRefreshOrLoadMore(enable: Boolean): Boolean {
                calls.add(enable)
                return super.isEnableRefreshOrLoadMore(enable)
            }

            fun invokeKernelSetState(state: RefreshState) {
                mKernel.setState(state)
            }

            fun invokeOverSpinner() {
                overSpinner()
            }
        }
        layout.setEnableRefresh(true)
        layout.setEnableLoadMore(false)

        // 1. setState(None)，位移 0 -> 0 次调用
        calls.clear()
        layout.invokeKernelSetState(RefreshState.None)
        assertEquals(emptyList<Boolean>(), calls)

        // 2. setState(PullDownToRefresh) -> 仅 1 次调用 (mEnableRefresh = true)
        calls.clear()
        layout.invokeKernelSetState(RefreshState.PullDownToRefresh)
        assertEquals(listOf(true), calls)

        // 3. setState(PullUpToLoad) -> 仅 1 次调用 (mEnableLoadMore = false)
        calls.clear()
        layout.invokeKernelSetState(RefreshState.PullUpToLoad)
        assertEquals(listOf(false), calls)

        // 4. setState(PullDownCanceled)，位移 0 -> 仅 1 次调用 (mEnableRefresh = true)，递归 setState(None) 为 0 次
        calls.clear()
        layout.invokeKernelSetState(RefreshState.PullDownCanceled)
        assertEquals(listOf(true), calls)

        // 5. 空闲状态下 overSpinner() -> 0 次调用
        calls.clear()
        layout.invokeOverSpinner()
        assertEquals(emptyList<Boolean>(), calls)
    }

    @Test
    fun detachInsideRegularTouchPullDownAndPullUpCallbacks_abortsDragAndClearsTouchState() {
        // 1. 常规下拉触摸在 PullDownToRefresh 回调内移除布局
        run {
            val parent = FrameLayout(context)
            val layout = createAttachedLayout()
            parent.addView(layout)
            var refreshCount = 0
            layout.setOnRefreshListener { refreshCount++ }
            layout.setOnMultiListener(
                object : com.scwang.smart.refresh.layout.simple.SimpleMultiListener() {
                    override fun onStateChanged(
                        refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout,
                        oldState: RefreshState,
                        newState: RefreshState,
                    ) {
                        if (newState === RefreshState.PullDownToRefresh) {
                            parent.removeView(layout)
                            layout.invokeDetach()
                        }
                    }
                },
            )

            val down = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 200f, 100f, 0)
            val move = MotionEvent.obtain(0L, 16L, MotionEvent.ACTION_MOVE, 200f, 160f, 0)
            layout.dispatchTouchEvent(down)
            layout.dispatchTouchEvent(move)
            down.recycle()
            move.recycle()

            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, layout.spinnerValue)
            assertFalse(layout.isBeingDraggedValue)
            assertEquals('n', layout.dragDirectionValue)
            assertEquals(0, refreshCount)
        }

        // 2. 常规上拉触摸在 PullUpToLoad 回调内移除布局（含自动加载开启场景）
        run {
            val parent = FrameLayout(context)
            val layout = createAttachedLayout()
            layout.setEnableAutoLoadMore(true)
            layout.setReboundDuration(80)
            parent.addView(layout)
            var loadMoreCount = 0
            layout.setOnLoadMoreListener { loadMoreCount++ }
            layout.setOnMultiListener(
                object : com.scwang.smart.refresh.layout.simple.SimpleMultiListener() {
                    override fun onStateChanged(
                        refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout,
                        oldState: RefreshState,
                        newState: RefreshState,
                    ) {
                        if (newState === RefreshState.PullUpToLoad) {
                            parent.removeView(layout)
                            layout.invokeDetach()
                        }
                    }
                },
            )

            val down = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 200f, 300f, 0)
            val move = MotionEvent.obtain(0L, 16L, MotionEvent.ACTION_MOVE, 200f, 220f, 0)
            layout.dispatchTouchEvent(down)
            layout.dispatchTouchEvent(move)
            down.recycle()
            move.recycle()

            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, layout.spinnerValue)
            assertFalse(layout.isBeingDraggedValue)
            assertEquals('n', layout.dragDirectionValue)
            assertEquals(0, loadMoreCount)

            shadowOf(Looper.getMainLooper()).idleFor(850L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, layout.spinnerValue)
            assertEquals(0, loadMoreCount)
        }
    }

    @Test
    fun detachAndReattachInsideRegularTouchDrag_invalidatesOldDragAndAllowsNextDrag() {
        val parentA = FrameLayout(context)
        val parentB = FrameLayout(context)
        val layout = createAttachedLayout()
        parentA.addView(layout)

        var moved = false
        layout.setOnMultiListener(
            object : com.scwang.smart.refresh.layout.simple.SimpleMultiListener() {
                override fun onStateChanged(
                    refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout,
                    oldState: RefreshState,
                    newState: RefreshState,
                ) {
                    if (!moved && newState === RefreshState.PullDownToRefresh) {
                        moved = true
                        parentA.removeView(layout)
                        layout.invokeDetach()
                        parentB.addView(layout)
                        layout.invokeAttach()
                    }
                }
            },
        )

        val down1 = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 200f, 100f, 0)
        val move1 = MotionEvent.obtain(0L, 16L, MotionEvent.ACTION_MOVE, 200f, 180f, 0)
        layout.dispatchTouchEvent(down1)
        layout.dispatchTouchEvent(move1)
        down1.recycle()
        move1.recycle()

        // 同步重挂载后，旧手势不得继续推进偏移或残留拖动标志
        assertTrue(moved)
        assertEquals(RefreshState.None, layout.getState())
        assertEquals(0, layout.spinnerValue)
        assertFalse(layout.isBeingDraggedValue)
        assertEquals('n', layout.dragDirectionValue)

        // 在新父容器上发起全新常规下拉手势应正常工作
        val down2 = MotionEvent.obtain(100L, 100L, MotionEvent.ACTION_DOWN, 200f, 100f, 0)
        val move2 = MotionEvent.obtain(100L, 116L, MotionEvent.ACTION_MOVE, 200f, 200f, 0)
        val up2 = MotionEvent.obtain(100L, 132L, MotionEvent.ACTION_UP, 200f, 200f, 0)
        layout.dispatchTouchEvent(down2)
        layout.dispatchTouchEvent(move2)
        assertEquals(RefreshState.PullDownToRefresh, layout.getState())
        assertTrue(layout.spinnerValue > 0)
        assertTrue(layout.isBeingDraggedValue)
        layout.dispatchTouchEvent(up2)
        down2.recycle()
        move2.recycle()
        up2.recycle()
    }

    @Test
    fun detachInsideAutoRefreshAndAutoLoadMoreCallbacks_doesNotStartAnimatorOrFireListeners() {
        for (delayed in listOf(0, 90)) {
            // autoRefresh（立即 / 延时）
            run {
                val parent = FrameLayout(context)
                val layout = createAttachedLayout()
                parent.addView(layout)
                var refreshCount = 0
                layout.setOnRefreshListener { refreshCount++ }
                layout.setOnMultiListener(
                    object : com.scwang.smart.refresh.layout.simple.SimpleMultiListener() {
                        override fun onStateChanged(
                            refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout,
                            oldState: RefreshState,
                            newState: RefreshState,
                        ) {
                            if (newState === RefreshState.PullDownToRefresh) {
                                parent.removeView(layout)
                                layout.invokeDetach()
                            }
                        }
                    },
                )

                assertTrue(layout.autoRefresh(delayed, 120, 1f, false))
                shadowOf(Looper.getMainLooper()).idleFor(850L, TimeUnit.MILLISECONDS)

                assertEquals(RefreshState.None, layout.getState())
                assertEquals(0, layout.spinnerValue)
                assertNull(layout.reboundAnimatorValue)
                assertEquals(0, refreshCount)
            }

            // autoLoadMore（立即 / 延时）
            run {
                val parent = FrameLayout(context)
                val layout = createAttachedLayout()
                parent.addView(layout)
                var loadMoreCount = 0
                layout.setOnLoadMoreListener { loadMoreCount++ }
                layout.setOnMultiListener(
                    object : com.scwang.smart.refresh.layout.simple.SimpleMultiListener() {
                        override fun onStateChanged(
                            refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout,
                            oldState: RefreshState,
                            newState: RefreshState,
                        ) {
                            if (newState === RefreshState.PullUpToLoad) {
                                parent.removeView(layout)
                                layout.invokeDetach()
                            }
                        }
                    },
                )

                assertTrue(layout.autoLoadMore(delayed, 120, 1f, false))
                shadowOf(Looper.getMainLooper()).idleFor(850L, TimeUnit.MILLISECONDS)

                assertEquals(RefreshState.None, layout.getState())
                assertEquals(0, layout.spinnerValue)
                assertNull(layout.reboundAnimatorValue)
                assertEquals(0, loadMoreCount)
            }
        }
    }

    @Test
    fun detachInsideRefreshingAndLoadingStateChangedCallbacks_doesNotFireBusinessListeners() {
        // 1. 进入 Refreshing 回调时移除布局，不得触发 onRefresh / multiListener.onRefresh
        run {
            val parent = FrameLayout(context)
            val layout = createAttachedLayout()
            parent.addView(layout)
            var refreshCount = 0
            var multiRefreshCount = 0
            layout.setOnRefreshListener { refreshCount++ }
            layout.setOnMultiListener(
                object : com.scwang.smart.refresh.layout.simple.SimpleMultiListener() {
                    override fun onRefresh(refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout) {
                        multiRefreshCount++
                    }

                    override fun onStateChanged(
                        refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout,
                        oldState: RefreshState,
                        newState: RefreshState,
                    ) {
                        if (newState === RefreshState.Refreshing) {
                            parent.removeView(layout)
                            layout.invokeDetach()
                        }
                    }
                },
            )

            // 通过 autoRefresh 走到 Refreshing
            assertTrue(layout.autoRefresh(0, 100, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(600L, TimeUnit.MILLISECONDS)

            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, layout.spinnerValue)
            assertEquals(0, refreshCount)
            assertEquals(0, multiRefreshCount)

            // 重新挂载后通过 setStateRefreshing(true) 直接验证释放路径同样受保护
            parent.addView(layout)
            layout.invokeAttach()
            layout.invokeSetStateRefreshing(true)
            shadowOf(Looper.getMainLooper()).idleFor(600L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, layout.spinnerValue)
            assertEquals(0, refreshCount)
            assertEquals(0, multiRefreshCount)
        }

        // 2. 进入 Loading 回调时移除布局（直接触发 setStateDirectLoading 与 setStateLoading）
        run {
            val parent = FrameLayout(context)
            val layout = createAttachedLayout()
            parent.addView(layout)
            var loadMoreCount = 0
            var multiLoadMoreCount = 0
            layout.setOnLoadMoreListener { loadMoreCount++ }
            layout.setOnMultiListener(
                object : com.scwang.smart.refresh.layout.simple.SimpleMultiListener() {
                    override fun onLoadMore(refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout) {
                        multiLoadMoreCount++
                    }

                    override fun onStateChanged(
                        refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout,
                        oldState: RefreshState,
                        newState: RefreshState,
                    ) {
                        if (newState === RefreshState.Loading) {
                            parent.removeView(layout)
                            layout.invokeDetach()
                        }
                    }
                },
            )

            layout.invokeSetStateDirectLoading(true)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, layout.spinnerValue)
            assertEquals(0, loadMoreCount)
            assertEquals(0, multiLoadMoreCount)

            // 重新挂载并通过 setStateLoading(true) 验证释放路径同样受保护
            parent.addView(layout)
            layout.invokeAttach()
            layout.invokeSetStateLoading(true)
            shadowOf(Looper.getMainLooper()).idleFor(600L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, layout.spinnerValue)
            assertEquals(0, loadMoreCount)
            assertEquals(0, multiLoadMoreCount)
        }
    }

    @Test
    fun detachInsideCustomScrollBoundaryDecider_doesNotEnterDragStateOrMoveSpinner() {
        // 1. canRefresh() 内移除布局并返回 true
        run {
            val parent = FrameLayout(context)
            val layout = createAttachedLayout()
            parent.addView(layout)
            val content = layout.getChildAt(0)
            layout.setScrollBoundaryDecider(
                object : com.scwang.smart.refresh.layout.listener.ScrollBoundaryDecider {
                    override fun canRefresh(content: View): Boolean {
                        parent.removeView(layout)
                        layout.invokeDetach()
                        return true
                    }

                    override fun canLoadMore(content: View): Boolean = false
                },
            )

            assertTrue(
                ViewParentCompat.onStartNestedScroll(
                    layout,
                    content,
                    content,
                    ViewCompat.SCROLL_AXIS_VERTICAL,
                    ViewCompat.TYPE_TOUCH,
                ),
            )
            ViewParentCompat.onNestedScrollAccepted(
                layout,
                content,
                content,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_TOUCH,
            )
            val consumed = IntArray(2)
            ViewParentCompat.onNestedScroll(layout, content, 0, 0, 0, -100, ViewCompat.TYPE_TOUCH, consumed)

            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, layout.spinnerValue)
            assertEquals(0, layout.totalUnconsumedValue)
            assertEquals(0, consumed[1])
            assertFalse(layout.nestedInProgressValue)
        }

        // 2. canLoadMore() 内移除布局并返回 true（开启自动加载也不得触发）
        run {
            val parent = FrameLayout(context)
            val layout = createAttachedLayout()
            layout.setEnableAutoLoadMore(true)
            layout.setReboundDuration(80)
            parent.addView(layout)
            val content = layout.getChildAt(0)
            var loadMoreCount = 0
            layout.setOnLoadMoreListener { loadMoreCount++ }
            layout.setScrollBoundaryDecider(
                object : com.scwang.smart.refresh.layout.listener.ScrollBoundaryDecider {
                    override fun canRefresh(content: View): Boolean = false

                    override fun canLoadMore(content: View): Boolean {
                        parent.removeView(layout)
                        layout.invokeDetach()
                        return true
                    }
                },
            )

            assertTrue(
                ViewParentCompat.onStartNestedScroll(
                    layout,
                    content,
                    content,
                    ViewCompat.SCROLL_AXIS_VERTICAL,
                    ViewCompat.TYPE_TOUCH,
                ),
            )
            ViewParentCompat.onNestedScrollAccepted(
                layout,
                content,
                content,
                ViewCompat.SCROLL_AXIS_VERTICAL,
                ViewCompat.TYPE_TOUCH,
            )
            val consumed = IntArray(2)
            ViewParentCompat.onNestedScroll(layout, content, 0, 0, 0, 100, ViewCompat.TYPE_TOUCH, consumed)

            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, layout.spinnerValue)
            assertEquals(0, layout.totalUnconsumedValue)
            assertEquals(0, consumed[1])
            assertFalse(layout.nestedInProgressValue)
            assertEquals(0, loadMoreCount)

            shadowOf(Looper.getMainLooper()).idleFor(850L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, layout.spinnerValue)
            assertEquals(0, loadMoreCount)
        }
    }

    @Test
    fun delayedFinishFromPreviousRound_doesNotCloseNextRefreshOrLoadMoreRound() {
        // 1. 刷新方向：第一轮预约 finishRefresh(1200) 后提前 finishRefresh(0)，再启动第二轮刷新
        run {
            val layout = createAttachedLayout()
            var refreshCount = 0
            layout.setOnRefreshListener { refreshCount++ }

            assertTrue(layout.autoRefresh(0, 100, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Refreshing, layout.getState())
            assertEquals(1, refreshCount)

            // 第一轮预约延时结束，随后立即提前结束
            layout.finishRefresh(1200)
            layout.finishRefresh(0)
            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())

            // 启动第二轮刷新并确认进入 Refreshing
            assertTrue(layout.autoRefresh(0, 100, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(450L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Refreshing, layout.getState())
            assertEquals(2, refreshCount)

            // 推进超过第一轮 1200ms 预约到期点，第二轮仍必须保持 Refreshing
            shadowOf(Looper.getMainLooper()).idleFor(900L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Refreshing, layout.getState())

            // 正常结束第二轮应顺利回到 None
            layout.finishRefresh(0)
            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
        }

        // 2. 加载方向：第一轮预约 finishLoadMore(1200) 后提前 finishLoadMore(0)，再启动第二轮加载
        run {
            val layout = createAttachedLayout()
            var loadMoreCount = 0
            layout.setOnLoadMoreListener { loadMoreCount++ }

            assertTrue(layout.autoLoadMore(0, 100, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Loading, layout.getState())
            assertEquals(1, loadMoreCount)

            layout.finishLoadMore(1200)
            layout.finishLoadMore(0)
            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())

            assertTrue(layout.autoLoadMore(0, 100, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(450L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Loading, layout.getState())
            assertEquals(2, loadMoreCount)

            shadowOf(Looper.getMainLooper()).idleFor(900L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Loading, layout.getState())

            layout.finishLoadMore(0)
            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
        }

        // 3. 保留合法语义：finish 可取消尚未开始的 autoRefresh/autoLoadMore，且同轮次预约的 finish 仍能生效
        run {
            val layout = createAttachedLayout()
            var refreshCount = 0
            layout.setOnRefreshListener { refreshCount++ }

            // 尚未开始的 autoRefresh(500) 可被 finishRefresh(100) 取消
            assertTrue(layout.autoRefresh(500, 100, 1f, false))
            layout.finishRefresh(100)
            shadowOf(Looper.getMainLooper()).idleFor(800L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(RefreshState.None, layout.viceStateValue)
            assertEquals(0, refreshCount)

            // 同一轮次内先 autoRefresh(100) 再预约 finishRefresh(600)，进入 Refreshing 后应按期结束
            assertTrue(layout.autoRefresh(100, 100, 1f, false))
            layout.finishRefresh(600)
            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Refreshing, layout.getState())
            assertEquals(1, refreshCount)

            shadowOf(Looper.getMainLooper()).idleFor(600L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
        }
    }

    @Test
    fun staleCustomAutoOpenCompletionCallback_isIgnoredAfterDetachReattachOrCancel() {
        val externalHandler = Handler(Looper.getMainLooper())

        class DelayedAutoOpenHeader(context: Context) : SimpleComponent(context, null, 0), RefreshHeader {
            var kernelRef: com.scwang.smart.refresh.layout.api.RefreshKernel? = null
            override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate
            override fun onInitialized(
                kernel: com.scwang.smart.refresh.layout.api.RefreshKernel,
                height: Int,
                maxDragHeight: Int,
            ) {
                kernelRef = kernel
            }

            override fun autoOpen(duration: Int, dragRate: Float, animationOnly: Boolean): Boolean {
                externalHandler.postDelayed(
                    { kernelRef?.onAutoRefreshAnimationEnd(null, animationOnly) },
                    90L,
                )
                return true
            }
        }

        class DelayedAutoOpenFooter(context: Context) : SimpleComponent(context, null, 0), RefreshFooter {
            var kernelRef: com.scwang.smart.refresh.layout.api.RefreshKernel? = null
            override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate
            override fun setNoMoreData(noMoreData: Boolean): Boolean = true
            override fun onInitialized(
                kernel: com.scwang.smart.refresh.layout.api.RefreshKernel,
                height: Int,
                maxDragHeight: Int,
            ) {
                kernelRef = kernel
            }

            override fun autoOpen(duration: Int, dragRate: Float, animationOnly: Boolean): Boolean {
                externalHandler.postDelayed(
                    { kernelRef?.onAutoLoadMoreAnimationEnd(null, animationOnly) },
                    90L,
                )
                return true
            }
        }

        fun createWithCustomComponents(): Triple<TestRefreshLayout, DelayedAutoOpenHeader, DelayedAutoOpenFooter> {
            val layout = TestRefreshLayout(context)
            val header = DelayedAutoOpenHeader(context)
            val footer = DelayedAutoOpenFooter(context)
            val content = View(context)
            layout.setRefreshHeader(header, 400, 120)
            layout.setRefreshFooter(footer, 400, 100)
            layout.setRefreshContent(content)
            layout.invokeAttach()
            layout.measure(
                View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
            )
            layout.layout(0, 0, 400, 800)
            return Triple(layout, header, footer)
        }

        // 1. 正常挂载对照组：自定义 autoOpen 完成后正常进入 Refreshing / Loading 且仅触发一次
        run {
            val (layout, header, footer) = createWithCustomComponents()
            var refreshCount = 0
            var loadMoreCount = 0
            layout.setOnRefreshListener { refreshCount++ }
            layout.setOnLoadMoreListener { loadMoreCount++ }

            assertTrue(layout.autoRefresh(0, 120, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Refreshing, layout.getState())
            assertEquals(1, refreshCount)
            // 重复调用过期回调不得再次触发
            header.kernelRef?.onAutoRefreshAnimationEnd(null, false)
            assertEquals(1, refreshCount)

            layout.finishRefresh(0)
            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())

            assertTrue(layout.autoLoadMore(0, 120, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Loading, layout.getState())
            assertEquals(1, loadMoreCount)
            footer.kernelRef?.onAutoLoadMoreAnimationEnd(null, false)
            assertEquals(1, loadMoreCount)
        }

        // 2. 启动后立即脱离窗口：自定义组件未取消自身异步回调时，不得在脱离后触发业务
        run {
            val parent = FrameLayout(context)
            val (layout, _, _) = createWithCustomComponents()
            parent.addView(layout)
            var refreshCount = 0
            var loadMoreCount = 0
            layout.setOnRefreshListener { refreshCount++ }
            layout.setOnLoadMoreListener { loadMoreCount++ }

            assertTrue(layout.autoRefresh(0, 120, 1f, false))
            parent.removeView(layout)
            layout.invokeDetach()
            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, layout.spinnerValue)
            assertEquals(0, refreshCount)

            parent.addView(layout)
            layout.invokeAttach()
            assertTrue(layout.autoLoadMore(0, 120, 1f, false))
            parent.removeView(layout)
            layout.invokeDetach()
            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, layout.spinnerValue)
            assertEquals(0, loadMoreCount)
        }

        // 3. 启动后脱离并立即重挂载（未发起新一轮操作）：旧回调不得误触发
        run {
            val parent = FrameLayout(context)
            val (layout, _, _) = createWithCustomComponents()
            parent.addView(layout)
            var refreshCount = 0
            var loadMoreCount = 0
            layout.setOnRefreshListener { refreshCount++ }
            layout.setOnLoadMoreListener { loadMoreCount++ }

            assertTrue(layout.autoRefresh(0, 120, 1f, false))
            parent.removeView(layout)
            layout.invokeDetach()
            parent.addView(layout)
            layout.invokeAttach()
            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, refreshCount)

            assertTrue(layout.autoLoadMore(0, 120, 1f, false))
            parent.removeView(layout)
            layout.invokeDetach()
            parent.addView(layout)
            layout.invokeAttach()
            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, loadMoreCount)
        }

        // 4. 启动后被 closeHeaderOrFooter() 取消：迟到的自定义回调不得复活已取消的刷新
        run {
            val (layout, _, _) = createWithCustomComponents()
            var refreshCount = 0
            layout.setOnRefreshListener { refreshCount++ }

            assertTrue(layout.autoRefresh(0, 120, 1f, false))
            layout.closeHeaderOrFooter()
            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(0, refreshCount)
        }
    }

    @Test
    fun detachBeforeDelayedAutoOpenStarts_clearsViceStateWithoutSpuriousNotification() {
        // 1. 延时 autoRefresh(300) 启动前脱离再重挂载
        run {
            val parent = FrameLayout(context)
            val layout = createAttachedLayout()
            parent.addView(layout)
            val stateEvents = mutableListOf<Pair<RefreshState, RefreshState>>()
            var refreshCount = 0
            layout.setOnRefreshListener { refreshCount++ }
            layout.setOnMultiListener(
                object : com.scwang.smart.refresh.layout.simple.SimpleMultiListener() {
                    override fun onStateChanged(
                        refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout,
                        oldState: RefreshState,
                        newState: RefreshState,
                    ) {
                        stateEvents.add(oldState to newState)
                    }
                },
            )

            assertTrue(layout.autoRefresh(300, 100, 1f, false))
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(RefreshState.Refreshing, layout.viceStateValue)

            parent.removeView(layout)
            layout.invokeDetach()
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(RefreshState.None, layout.viceStateValue)
            assertTrue(stateEvents.isEmpty())

            parent.addView(layout)
            layout.invokeAttach()
            shadowOf(Looper.getMainLooper()).idleFor(450L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(RefreshState.None, layout.viceStateValue)
            assertEquals(0, refreshCount)
            assertTrue(stateEvents.isEmpty())

            // 重挂载后新一轮 autoRefresh 正常工作
            assertTrue(layout.autoRefresh(0, 100, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Refreshing, layout.getState())
            assertEquals(1, refreshCount)
        }

        // 2. 延时 autoLoadMore(300) 启动前脱离再重挂载
        run {
            val parent = FrameLayout(context)
            val layout = createAttachedLayout()
            parent.addView(layout)
            val stateEvents = mutableListOf<Pair<RefreshState, RefreshState>>()
            var loadMoreCount = 0
            layout.setOnLoadMoreListener { loadMoreCount++ }
            layout.setOnMultiListener(
                object : com.scwang.smart.refresh.layout.simple.SimpleMultiListener() {
                    override fun onStateChanged(
                        refreshLayout: com.scwang.smart.refresh.layout.api.RefreshLayout,
                        oldState: RefreshState,
                        newState: RefreshState,
                    ) {
                        stateEvents.add(oldState to newState)
                    }
                },
            )

            assertTrue(layout.autoLoadMore(300, 100, 1f, false))
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(RefreshState.Loading, layout.viceStateValue)

            parent.removeView(layout)
            layout.invokeDetach()
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(RefreshState.None, layout.viceStateValue)
            assertTrue(stateEvents.isEmpty())

            parent.addView(layout)
            layout.invokeAttach()
            shadowOf(Looper.getMainLooper()).idleFor(450L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertEquals(RefreshState.None, layout.viceStateValue)
            assertEquals(0, loadMoreCount)
            assertTrue(stateEvents.isEmpty())

            assertTrue(layout.autoLoadMore(0, 100, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Loading, layout.getState())
            assertEquals(1, loadMoreCount)
        }
    }

    @Test
    fun scopedAutoOpenComponent_isolatesOverlappingCallbacksAcrossBothDirectionsAndInversions() {
        val externalHandler = Handler(Looper.getMainLooper())

        class ScopedHeader(context: Context) :
            SimpleComponent(context, null, 0),
            RefreshHeader,
            com.scwang.smart.refresh.layout.api.ScopedAutoOpenComponent {
            var nextDelayMs: Long = 180L
            var lastCallback: com.scwang.smart.refresh.layout.api.AutoOpenCompleteCallback? = null

            override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate

            override fun autoOpen(
                duration: Int,
                dragRate: Float,
                animationOnly: Boolean,
                onComplete: com.scwang.smart.refresh.layout.api.AutoOpenCompleteCallback,
            ): Boolean {
                lastCallback = onComplete
                externalHandler.postDelayed({ onComplete.onComplete() }, nextDelayMs)
                return true
            }
        }

        class ScopedFooter(context: Context) :
            SimpleComponent(context, null, 0),
            RefreshFooter,
            com.scwang.smart.refresh.layout.api.ScopedAutoOpenComponent {
            var nextDelayMs: Long = 180L
            var lastCallback: com.scwang.smart.refresh.layout.api.AutoOpenCompleteCallback? = null

            override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate
            override fun setNoMoreData(noMoreData: Boolean): Boolean = true

            override fun autoOpen(
                duration: Int,
                dragRate: Float,
                animationOnly: Boolean,
                onComplete: com.scwang.smart.refresh.layout.api.AutoOpenCompleteCallback,
            ): Boolean {
                lastCallback = onComplete
                externalHandler.postDelayed({ onComplete.onComplete() }, nextDelayMs)
                return true
            }
        }

        fun createScopedLayout(): Triple<TestRefreshLayout, ScopedHeader, ScopedFooter> {
            val layout = TestRefreshLayout(context)
            val header = ScopedHeader(context)
            val footer = ScopedFooter(context)
            val content = View(context)
            layout.setRefreshHeader(header, 400, 120)
            layout.setRefreshFooter(footer, 400, 100)
            layout.setRefreshContent(content)
            layout.invokeAttach()
            layout.measure(
                View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
            )
            layout.layout(0, 0, 400, 800)
            return Triple(layout, header, footer)
        }

        // 1. 刷新方向：第 1 轮 animationOnly=false (180ms) -> 30ms 后 detach+reattach -> 第 2 轮 animationOnly=true (650ms)
        run {
            val parent = FrameLayout(context)
            val triple = createScopedLayout()
            val layout = triple.first
            val header = triple.second
            parent.addView(layout)
            var refreshCount = 0
            layout.setOnRefreshListener { refreshCount++ }

            header.nextDelayMs = 180L
            assertTrue(layout.autoRefresh(0, 180, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(30L, TimeUnit.MILLISECONDS)

            parent.removeView(layout)
            layout.invokeDetach()
            parent.addView(layout)
            layout.invokeAttach()

            header.nextDelayMs = 650L
            assertTrue(layout.autoRefresh(0, 650, 1f, true))

            // 推进 400ms（已越过第 1 轮 180ms 回调，未到第 2 轮 650ms）：旧回调必须被忽略，仍停留在 PullDownToRefresh
            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.PullDownToRefresh, layout.getState())
            assertEquals(0, refreshCount)

            // 再推进 350ms（第 2 轮完成）：进入 Refreshing 且因 animationOnly=true 业务回调保持 0
            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Refreshing, layout.getState())
            assertEquals(0, refreshCount)
        }

        // 2. 刷新方向反转：第 1 轮 animationOnly=true (180ms) -> detach+reattach -> 第 2 轮 animationOnly=false (650ms)
        run {
            val parent = FrameLayout(context)
            val triple = createScopedLayout()
            val layout = triple.first
            val header = triple.second
            parent.addView(layout)
            var refreshCount = 0
            layout.setOnRefreshListener { refreshCount++ }

            header.nextDelayMs = 180L
            assertTrue(layout.autoRefresh(0, 180, 1f, true))
            shadowOf(Looper.getMainLooper()).idleFor(30L, TimeUnit.MILLISECONDS)

            parent.removeView(layout)
            layout.invokeDetach()
            parent.addView(layout)
            layout.invokeAttach()

            header.nextDelayMs = 650L
            assertTrue(layout.autoRefresh(0, 650, 1f, false))

            // 旧的 animationOnly=true 回调不得吞掉第 2 轮真实请求
            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.PullDownToRefresh, layout.getState())
            assertEquals(0, refreshCount)

            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Refreshing, layout.getState())
            assertEquals(1, refreshCount)
            // 重复调用第 2 轮回调不得再次触发
            header.lastCallback?.onComplete()
            assertEquals(1, refreshCount)
        }

        // 3. 加载方向正反重叠（false -> true 与 true -> false）
        for (pair in listOf(false to true, true to false)) {
            val firstAnimOnly = pair.first
            val secondAnimOnly = pair.second
            val parent = FrameLayout(context)
            val triple = createScopedLayout()
            val layout = triple.first
            val footer = triple.third
            parent.addView(layout)
            var loadMoreCount = 0
            layout.setOnLoadMoreListener { loadMoreCount++ }

            footer.nextDelayMs = 180L
            assertTrue(layout.autoLoadMore(0, 180, 1f, firstAnimOnly))
            shadowOf(Looper.getMainLooper()).idleFor(30L, TimeUnit.MILLISECONDS)

            parent.removeView(layout)
            layout.invokeDetach()
            parent.addView(layout)
            layout.invokeAttach()

            footer.nextDelayMs = 650L
            assertTrue(layout.autoLoadMore(0, 650, 1f, secondAnimOnly))

            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.PullUpToLoad, layout.getState())
            assertEquals(0, loadMoreCount)

            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Loading, layout.getState())
            assertEquals(if (secondAnimOnly) 0 else 1, loadMoreCount)
            footer.lastCallback?.onComplete()
            assertEquals(if (secondAnimOnly) 0 else 1, loadMoreCount)
        }
    }
}
