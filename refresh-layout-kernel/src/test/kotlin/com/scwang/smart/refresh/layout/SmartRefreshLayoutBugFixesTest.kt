package com.scwang.smart.refresh.layout

import android.content.Context
import android.graphics.PointF
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Space
import androidx.test.core.app.ApplicationProvider
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshKernel
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.DimensionStatus
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.constant.SpinnerStyle
import com.scwang.smart.refresh.layout.simple.SimpleComponent
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener
import com.scwang.smart.refresh.layout.util.SmartUtil
import com.scwang.smart.refresh.layout.wrapper.RefreshContentWrapper
import com.scwang.smart.refresh.layout.wrapper.RefreshFooterWrapper
import com.scwang.smart.refresh.layout.wrapper.RefreshHeaderWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class SmartRefreshLayoutBugFixesTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private class TestRefreshLayout(context: Context) : SmartRefreshLayout(context) {
        val kernelRef: RefreshKernel
            get() = mKernel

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

        var spinnerValue: Int
            get() = mSpinner
            set(value) {
                mSpinner = value
            }

        fun invokeAttach() {
            onAttachedToWindow()
        }

        fun invokeDetach() {
            onDetachedFromWindow()
        }

        fun invokeStartFlingIfNeed(velocity: Float): Boolean = startFlingIfNeed(velocity)

        fun invokeSetStateDirectLoading(trigger: Boolean) = setStateDirectLoading(trigger)

        fun invokeSetStateRefreshing(notify: Boolean) = setStateRefreshing(notify)

        fun invokeMoveSpinnerInfinitely(spinner: Float) = moveSpinnerInfinitely(spinner)

        fun isScrollerFinished(): Boolean = mScroller!!.isFinished

        fun hasVelocityTracker(): Boolean = mVelocityTracker != null
    }

    private class TestHeader(
        context: Context,
        private val style: SpinnerStyle = SpinnerStyle.Translate,
    ) : SimpleComponent(context, null, 0), RefreshHeader {
        var lastPercent: Float = -1f

        override fun getSpinnerStyle(): SpinnerStyle = style

        override fun onMoving(
            isDragging: Boolean,
            percent: Float,
            offset: Int,
            height: Int,
            maxDragHeight: Int,
        ) {
            lastPercent = percent
        }
    }

    private class TestFooter(
        context: Context,
        private val style: SpinnerStyle = SpinnerStyle.Translate,
        private val supportsNoMoreData: Boolean = true,
    ) : SimpleComponent(context, null, 0), RefreshFooter {
        var lastPercent: Float = -1f
        var noMoreDataFlag: Boolean = false

        override fun getSpinnerStyle(): SpinnerStyle = style

        override fun setNoMoreData(noMoreData: Boolean): Boolean {
            noMoreDataFlag = noMoreData
            return supportsNoMoreData
        }

        override fun onMoving(
            isDragging: Boolean,
            percent: Float,
            offset: Int,
            height: Int,
            maxDragHeight: Int,
        ) {
            lastPercent = percent
        }
    }

    @Test
    fun `DimensionStatus DeadLock has distinct ordinal 11 and unNotify returns DeadLockUnNotify`() {
        assertEquals(10, DimensionStatus.DeadLockUnNotify.ordinal)
        assertEquals(11, DimensionStatus.DeadLock.ordinal)
        assertSame(DimensionStatus.DeadLockUnNotify, DimensionStatus.DeadLock.unNotify())
        assertSame(DimensionStatus.DeadLock, DimensionStatus.DeadLockUnNotify.notified())
        assertFalse(DimensionStatus.DeadLock.canReplaceWith(DimensionStatus.DeadLockUnNotify))
        assertFalse(DimensionStatus.DeadLock.canReplaceWith(DimensionStatus.CodeExact))
        assertTrue(DimensionStatus.DeadLockUnNotify.canReplaceWith(DimensionStatus.DeadLock))
        for (status in DimensionStatus.values) {
            assertSame(status, DimensionStatus.values[status.ordinal])
        }
    }

    @Test
    fun `RefreshKernel setState returns non-null kernel for fluent chaining`() {
        val layout = TestRefreshLayout(context)
        val returned = layout.kernelRef.setState(RefreshState.PullDownToRefresh)
        assertSame(layout.kernelRef, returned)
    }

    @Test
    fun `SimpleComponent equals and hashCode satisfy contract`() {
        val view = View(context)
        val headerWrapper = RefreshHeaderWrapper(view)
        val footerWrapper = RefreshFooterWrapper(view)

        assertTrue(headerWrapper == footerWrapper)
        assertEquals(headerWrapper.hashCode(), footerWrapper.hashCode())
        assertEquals(view.hashCode(), headerWrapper.hashCode())
    }

    @Test
    fun `SmartUtil dp2px rounds negative values symmetrically and hit-test respects translation`() {
        assertEquals(-SmartUtil.dp2px(10f), SmartUtil.dp2px(-10f))

        val parent = FrameLayout(context)
        val child = View(context)
        parent.addView(child)
        parent.layout(0, 0, 200, 200)
        child.layout(0, 0, 50, 50)
        child.translationX = 60f
        child.translationY = 40f

        val outPoint = PointF()
        assertFalse(SmartUtil.isTransformedTouchPointInView(parent, child, 10f, 10f, outPoint))
        assertTrue(SmartUtil.isTransformedTouchPointInView(parent, child, 70f, 50f, outPoint))
        assertEquals(-60f, outPoint.x, 0.01f)
        assertEquals(-40f, outPoint.y, 0.01f)
    }

    @Test
    fun `onLayout places FooterFollowWhenNoMoreData without doubling paddingTop`() {
        val layout = TestRefreshLayout(context)
        val header = TestHeader(context)
        val footer = TestFooter(context)
        val content = View(context)

        layout.setPadding(0, 30, 0, 0)
        layout.setRefreshHeader(header, ViewGroup.LayoutParams.MATCH_PARENT, 100)
        layout.setRefreshContent(content, ViewGroup.LayoutParams.MATCH_PARENT, 200)
        layout.setRefreshFooter(footer, ViewGroup.LayoutParams.MATCH_PARENT, 80)
        layout.setEnableLoadMore(true)
        layout.setEnableFooterFollowWhenNoMoreData(true)
        layout.setNoMoreData(true)

        val wSpec = MeasureSpec.makeMeasureSpec(400, MeasureSpec.EXACTLY)
        val hSpec = MeasureSpec.makeMeasureSpec(600, MeasureSpec.EXACTLY)
        layout.measure(wSpec, hSpec)
        layout.layout(0, 0, 400, 600)

        // content.top = paddingTop (30), content.measuredHeight = 200 => content.bottom = 230
        assertEquals(30, content.top)
        assertEquals(230, content.bottom)
        assertEquals(230, footer.top)
    }

    @Test
    fun `startFlingIfNeed respects disabled overScrollBounce even when overScrollDrag is enabled`() {
        val layout = TestRefreshLayout(context)
        layout.setEnableRefresh(true)
        layout.setEnableOverScrollBounce(false)
        layout.setEnableOverScrollDrag(true)

        layout.invokeStartFlingIfNeed(3000f)
        assertTrue(
            "Over-scroll bounce disabled should not start virtual scroller fling on top",
            layout.isScrollerFinished(),
        )
    }

    @Test
    fun `moveSpinner guards against division by zero when header or footer height is zero`() {
        val layout = TestRefreshLayout(context)
        val header = TestHeader(context)
        val footer = TestFooter(context)
        layout.setRefreshHeader(header)
        layout.setRefreshFooter(footer)
        layout.setEnableRefresh(true)
        layout.setEnableLoadMore(true)

        layout.headerHeightValue = 0
        layout.footerHeightValue = 0

        layout.kernelRef.moveSpinner(50, true)
        assertFalse(header.lastPercent.isNaN())
        assertFalse(header.lastPercent.isInfinite())
        assertEquals(0f, header.lastPercent, 0f)

        layout.kernelRef.moveSpinner(-50, true)
        assertFalse(footer.lastPercent.isNaN())
        assertFalse(footer.lastPercent.isInfinite())
        assertEquals(0f, footer.lastPercent, 0f)
    }

    @Test
    fun `setNoMoreData uses headerTranslationContent flag rather than enableRefresh`() {
        val layout = TestRefreshLayout(context)
        val header = TestHeader(context, SpinnerStyle.FixedFront)
        val footer = TestFooter(context, SpinnerStyle.Translate)
        layout.setRefreshHeader(header)
        layout.setRefreshFooter(footer)
        layout.setEnableRefresh(true)
        layout.setEnableLoadMore(true)
        layout.setEnableHeaderTranslationContent(false)
        layout.setEnableFooterFollowWhenNoMoreData(true)
        layout.spinnerValue = 120

        layout.setNoMoreData(true)

        assertEquals(0f, footer.translationY, 0f)
    }

    @Test
    fun `finishRefresh handles boxed Boolean value equality and large delays without 16-bit overflow`() {
        val layout = TestRefreshLayout(context)
        val header = TestHeader(context)
        val footer = TestFooter(context)
        val content = View(context)
        layout.setRefreshHeader(header)
        layout.setRefreshFooter(footer)
        layout.setRefreshContent(content)
        layout.setEnableRefresh(true)
        layout.setEnableLoadMore(true)
        layout.invokeAttach()

        // 大于 32767ms 的延时不应因 16 位位移变成负数而立即执行
        layout.spinnerValue = layout.headerHeightValue
        layout.invokeSetStateRefreshing(false)
        assertEquals(RefreshState.Refreshing, layout.getState())
        layout.finishRefresh(40_000, true, false)
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)
        assertEquals(RefreshState.Refreshing, layout.getState())

        // 非缓存的 Boolean 实例应按值比较正常生效
        @Suppress("DEPRECATION")
        val nonCachedTrue: Boolean = java.lang.Boolean(true) as Boolean
        layout.finishRefresh(0, true, nonCachedTrue)
        assertTrue(footer.noMoreDataFlag)
    }

    @Test
    fun `OnMultiListener still receives onRefresh and onLoadMore when Header or Footer is absent`() {
        val layout = TestRefreshLayout(context)
        var refreshCount = 0
        var loadMoreCount = 0
        layout.setOnMultiListener(object : SimpleMultiListener() {
            override fun onRefresh(refreshLayout: RefreshLayout) {
                refreshCount++
            }

            override fun onLoadMore(refreshLayout: RefreshLayout) {
                loadMoreCount++
            }
        })

        layout.spinnerValue = layout.headerHeightValue
        layout.invokeSetStateRefreshing(true)
        assertEquals(1, refreshCount)

        layout.invokeSetStateDirectLoading(true)
        assertEquals(1, loadMoreCount)
    }

    @Test
    fun `autoLoadMore delayed callback skips onLoadMore if Loading already finished`() {
        val layout = TestRefreshLayout(context)
        val footer = TestFooter(context)
        val content = View(context)
        layout.setRefreshFooter(footer)
        layout.setRefreshContent(content)
        layout.setEnableLoadMore(true)
        layout.setEnableAutoLoadMore(true)
        layout.invokeAttach()

        var loadMoreCount = 0
        layout.setOnLoadMoreListener { loadMoreCount++ }

        layout.invokeMoveSpinnerInfinitely(-50f)
        assertEquals(RefreshState.Loading, layout.getState())

        // 在 mReboundDuration 延时触发前手动结束加载
        layout.finishLoadMore(0, true, false)
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)

        assertEquals(0, loadMoreCount)
    }

    @Test
    fun `onDetachedFromWindow recycles VelocityTracker and re-attach safely handles touch`() {
        val layout = TestRefreshLayout(context)
        layout.setRefreshContent(View(context))
        layout.invokeAttach()
        assertTrue(layout.hasVelocityTracker())

        layout.invokeDetach()
        assertFalse(layout.hasVelocityTracker())

        layout.invokeAttach()
        assertTrue(layout.hasVelocityTracker())

        val down = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 10f, 10f, 0)
        layout.dispatchTouchEvent(down)
        down.recycle()
    }

    @Test
    fun `RefreshContentWrapper setUpComponent preserves layoutParams and avoids duplicate wrapping`() {
        val layout = TestRefreshLayout(context)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        val fixedHeader = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                50,
            )
        }
        container.addView(fixedHeader)
        val originalParams = SmartRefreshLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        ).apply {
            topMargin = 12
        }
        layout.addView(container, originalParams)

        val wrapper = RefreshContentWrapper(container)
        wrapper.setUpComponent(layout.kernelRef, fixedHeader, null)

        val wrappedRoot = wrapper.getView()
        assertTrue(wrappedRoot is FrameLayout)
        val rootLp = wrappedRoot.layoutParams as? SmartRefreshLayout.LayoutParams
        assertNotNull(rootLp)
        assertEquals(12, rootLp!!.topMargin)
        assertTrue(container.getChildAt(0) is Space)
        assertTrue(fixedHeader.layoutParams is FrameLayout.LayoutParams)
        assertTrue(container.getChildAt(0).layoutParams !== fixedHeader.layoutParams)

        // 模拟 detach + re-attach 再次调用 setUpComponent，不应重复嵌套 FrameLayout
        wrapper.setUpComponent(layout.kernelRef, fixedHeader, null)
        assertSame(wrappedRoot, wrapper.getView())
    }
}
