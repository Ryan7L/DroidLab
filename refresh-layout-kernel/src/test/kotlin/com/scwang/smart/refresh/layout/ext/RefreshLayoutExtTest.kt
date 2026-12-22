package com.scwang.smart.refresh.layout.ext

import android.content.Context
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.constant.SpinnerStyle
import com.scwang.smart.refresh.layout.listener.ScrollBoundaryDecider
import com.scwang.smart.refresh.layout.simple.SimpleComponent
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
class RefreshLayoutExtTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private class TestRefreshLayout(context: Context) : SmartRefreshLayout(context) {
        val headerInsetStartValue: Int get() = mHeaderInsetStart
        val footerInsetStartValue: Int get() = mFooterInsetStart
        val enableRefreshValue: Boolean get() = mEnableRefresh
        val enableLoadMoreValue: Boolean get() = mEnableLoadMore
        val enablePureScrollValue: Boolean get() = mEnablePureScrollMode
        val enableOverScrollDragValue: Boolean get() = mEnableOverScrollDrag
        val enableOverScrollBounceValue: Boolean get() = mEnableOverScrollBounce
        val footerNoMoreDataValue: Boolean get() = mFooterNoMoreData
        val refreshContentRef get() = mRefreshContent
        var requestLayoutCount: Int = 0

        override fun requestLayout() {
            requestLayoutCount++
            super.requestLayout()
        }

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

        fun invokeSetStateRefreshing(notify: Boolean = true) {
            setStateRefreshing(notify)
        }

        fun invokeSetStateDirectLoading(trigger: Boolean = true) {
            setStateDirectLoading(trigger)
        }

        fun resetGlobalDefaults() {
            sHeaderCreator = null
            sFooterCreator = null
            sRefreshInitializer = null
        }
    }

    private class TestHeader(context: Context) : SimpleComponent(context, null, 0), RefreshHeader {
        var finishCount = 0
        var lastSuccess: Boolean? = null

        override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate

        override fun onFinish(refreshLayout: RefreshLayout, success: Boolean): Int {
            finishCount++
            lastSuccess = success
            return 0
        }
    }

    private class TestFooter(context: Context) : SimpleComponent(context, null, 0), RefreshFooter {
        var finishCount = 0
        var lastSuccess: Boolean? = null
        var noMoreDataFlag: Boolean = false

        override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate

        override fun onFinish(refreshLayout: RefreshLayout, success: Boolean): Int {
            finishCount++
            lastSuccess = success
            return 0
        }

        override fun setNoMoreData(noMoreData: Boolean): Boolean {
            noMoreDataFlag = noMoreData
            return true
        }
    }

    private fun createAttachedLayout(): Triple<TestRefreshLayout, TestHeader, TestFooter> {
        val layout = TestRefreshLayout(context)
        val header = TestHeader(context)
        val footer = TestFooter(context)
        layout.setRefreshHeader(header)
        layout.setRefreshFooter(footer)
        layout.setRefreshContent(FrameLayout(context))
        layout.headerHeightValue = 100
        layout.footerHeightValue = 100
        layout.invokeAttach()
        return Triple(layout, header, footer)
    }

    @Test
    fun doOnRefreshAndDoOnLoadMore_invokeCallbacks() {
        val (layout, _, _) = createAttachedLayout()
        var refreshTriggered = 0
        var loadMoreTriggered = 0

        layout.doOnRefresh { refreshTriggered++ }
        layout.doOnLoadMore { loadMoreTriggered++ }

        layout.spinnerValue = 100
        layout.invokeSetStateRefreshing(true)
        assertEquals(1, refreshTriggered)
        assertTrue(layout.isBusy)
        assertFalse(layout.isIdle)

        layout.finish(success = true, delayed = 0)
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)

        layout.spinnerValue = -100
        layout.invokeSetStateDirectLoading(true)
        assertEquals(1, loadMoreTriggered)
    }

    @Test
    fun doOnRefreshOrLoadMore_bindsBothCallbacks() {
        val (layout, _, _) = createAttachedLayout()
        var refreshCalled = false
        var loadMoreCalled = false

        layout.doOnRefreshOrLoadMore(
            onRefresh = { refreshCalled = true },
            onLoadMore = { loadMoreCalled = true },
        )

        layout.spinnerValue = 100
        layout.invokeSetStateRefreshing(true)
        assertTrue(refreshCalled)

        layout.finish(success = true, delayed = 0)
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)

        layout.spinnerValue = -100
        layout.invokeSetStateDirectLoading(true)
        assertTrue(loadMoreCalled)
    }

    @Test
    fun doOnMultiAndDoOnStateChanged_receiveEvents() {
        val (layout, _, _) = createAttachedLayout()
        val states = mutableListOf<RefreshState>()
        var headerFinishedSuccess: Boolean? = null

        layout.doOnMulti {
            onStateChanged { _, _, newState -> states.add(newState) }
            onHeaderFinish { _, success -> headerFinishedSuccess = success }
        }

        layout.spinnerValue = 100
        layout.invokeSetStateRefreshing(true)
        layout.finish(success = false, delayed = 0)
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)

        assertTrue(states.contains(RefreshState.Refreshing))
        assertTrue(states.contains(RefreshState.RefreshFinish))
        assertEquals(false, headerFinishedSuccess)

        val stateOnly = mutableListOf<RefreshState>()
        layout.doOnStateChanged { _, _, newState -> stateOnly.add(newState) }
        layout.spinnerValue = 100
        layout.invokeSetStateRefreshing(true)
        assertTrue(stateOnly.contains(RefreshState.Refreshing))
    }

    @Test
    fun finishAndFinishByPage_handleRefreshingLoadingAndNoMoreData() {
        val (layout, header, footer) = createAttachedLayout()
        assertTrue(layout.isIdle)
        assertFalse(layout.isBusy)

        // 1. 刷新成功且无更多数据
        layout.spinnerValue = 100
        layout.invokeSetStateRefreshing(true)
        assertTrue(layout.isBusy)

        layout.finish(success = true, hasMore = false, delayed = 0)
        assertTrue(layout.isFinishing)
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)

        assertEquals(1, header.finishCount)
        assertEquals(true, header.lastSuccess)
        assertTrue(layout.footerNoMoreDataValue)
        assertTrue(footer.noMoreDataFlag)

        // 2. 重置并测试 finishByPage 加载更多成功且无更多数据
        layout.resetNoMoreData()
        assertFalse(layout.footerNoMoreDataValue)

        layout.spinnerValue = -100
        layout.invokeSetStateDirectLoading(true)
        layout.finishByPage(isRefresh = false, success = true, hasMore = false, delayed = 0)
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)

        assertEquals(1, footer.finishCount)
        assertEquals(true, footer.lastSuccess)
        assertTrue(layout.footerNoMoreDataValue)

        // 3. 空闲态调用 finishAll 不产生副作用（不修改 noMoreData）
        layout.resetNoMoreData()
        layout.finishAll(success = true, noMoreData = true)
        assertFalse(layout.footerNoMoreDataValue)

        // 4. 空闲态调用 finish(hasMore = false) 仍按文档同步 noMoreData
        layout.finish(success = true, hasMore = false)
        assertTrue(layout.footerNoMoreDataValue)
    }

    @Test
    fun configAndPresetExtensions_applyExpectedFlags() {
        val (layout, _, _) = createAttachedLayout()

        val returned = layout.config {
            enablePureScroll(true)
        }
        assertSame(layout, returned)
        assertTrue(layout.enablePureScrollValue)
        assertTrue(layout.enableOverScrollDragValue)
        assertTrue(layout.enableOverScrollBounceValue)

        layout.enablePureScroll(false)
        assertFalse(layout.enablePureScrollValue)
        assertFalse(layout.enableOverScrollDragValue)
        assertFalse(layout.enableOverScrollBounceValue)

        layout.enableRefreshAndLoadMore(refresh = false, loadMore = true)
        assertFalse(layout.enableRefreshValue)
        assertTrue(layout.enableLoadMoreValue)
    }

    @Test
    fun setScrollBoundary_allowsPartialOverrideClearingReplacingAndPersistsContentNotFull() {
        val (layout, _, _) = createAttachedLayout()
        var customRefreshInvoked = false
        val content = layout.refreshContentRef!!
        assertTrue(content.canRefresh())

        layout.setScrollBoundary(
            canRefresh = {
                customRefreshInvoked = true
                false
            },
        )

        assertFalse(content.canRefresh())
        assertTrue(customRefreshInvoked)
        // 未覆写 canLoadMore 时走默认 SimpleBoundaryDecider，空 FrameLayout 可触发加载
        assertTrue(content.canLoadMore())

        // 清空边界判断器（传 null）后应恢复默认允许刷新
        layout.setScrollBoundaryDecider(null)
        assertTrue(content.canRefresh())

        // 重新禁止刷新后切换为普通 ScrollBoundaryDecider（返回 true），应立即生效
        layout.setScrollBoundary(canRefresh = { false })
        assertFalse(content.canRefresh())
        layout.setScrollBoundaryDecider(
            object : ScrollBoundaryDecider {
                override fun canRefresh(content: View): Boolean = true
                override fun canLoadMore(content: View): Boolean = true
            },
        )
        assertTrue(content.canRefresh())

        // 验证 enableLoadMoreWhenContentNotFull = false 在挂载前、挂载后、再次挂载与更换内容后均持续生效
        val freshLayout = TestRefreshLayout(context)
        freshLayout.setRefreshHeader(TestHeader(context))
        freshLayout.setRefreshFooter(TestFooter(context))
        freshLayout.setRefreshContent(FrameLayout(context))
        freshLayout.setScrollBoundary(enableLoadMoreWhenContentNotFull = false)

        // 首次挂载
        freshLayout.invokeAttach()
        assertFalse(freshLayout.refreshContentRef!!.canLoadMore())

        // detach 后再次挂载
        freshLayout.invokeDetach()
        freshLayout.invokeAttach()
        assertFalse(freshLayout.refreshContentRef!!.canLoadMore())

        // 更换内容视图后仍保持 false
        freshLayout.setRefreshContent(FrameLayout(context))
        assertFalse(freshLayout.refreshContentRef!!.canLoadMore())

        // 仅更新 canRefresh 而不传 enableLoadMoreWhenContentNotFull 时，不应覆盖已有 false 配置
        freshLayout.setScrollBoundary(canRefresh = { false })
        assertFalse(freshLayout.refreshContentRef!!.canLoadMore())
    }

    @Test
    fun applySystemBarsInsets_updatesHeaderAndFooterInsetStart() {
        val (layout, _, _) = createAttachedLayout()

        layout.applySystemBarsInsets(
            applyHeaderInset = true,
            applyFooterInset = true,
            includeDisplayCutout = false,
            extraHeaderInsetPx = 12,
            extraFooterInsetPx = 8,
        )

        val insets = WindowInsetsCompat.Builder()
            .setInsets(
                WindowInsetsCompat.Type.systemBars(),
                Insets.of(0, 64, 0, 48),
            )
            .build()

        ViewCompat.dispatchApplyWindowInsets(layout, insets)

        assertEquals(76, layout.headerInsetStartValue)
        assertEquals(56, layout.footerInsetStartValue)
        val layoutCountAfterFirst = layout.requestLayoutCount

        // 重复分发相同的 Insets 时不应再次触发 requestLayout()
        ViewCompat.dispatchApplyWindowInsets(layout, insets)
        assertEquals(layoutCountAfterFirst, layout.requestLayoutCount)
    }

    @Test
    fun companionDefaultBuilders_registerHeaderFooterAndInitializer() {
        val helper = TestRefreshLayout(context)
        try {
            var initializerCalled = false
            SmartRefreshLayout.setDefaultHeader { ctx, _ -> TestHeader(ctx) }
            SmartRefreshLayout.setDefaultFooter { ctx, _ -> TestFooter(ctx) }
            SmartRefreshLayout.setDefaultInitializer { _, layout ->
                initializerCalled = true
                layout.setEnableOverScrollBounce(false)
            }

            val freshLayout = TestRefreshLayout(context)
            freshLayout.setRefreshContent(View(context))
            freshLayout.invokeAttach()

            assertTrue(initializerCalled)
            assertNotNull(freshLayout.getRefreshHeader())
            assertNotNull(freshLayout.getRefreshFooter())
            assertFalse(freshLayout.enableOverScrollBounceValue)

            // 清空全局默认配置不再抛异常，后续新布局不触发旧初始化器
            SmartRefreshLayout.clearDefaultRefreshCreators()
            initializerCalled = false
            val clearedLayout = TestRefreshLayout(context)
            clearedLayout.setRefreshContent(View(context))
            clearedLayout.invokeAttach()
            assertFalse(initializerCalled)
        } finally {
            helper.resetGlobalDefaults()
        }
    }
}
