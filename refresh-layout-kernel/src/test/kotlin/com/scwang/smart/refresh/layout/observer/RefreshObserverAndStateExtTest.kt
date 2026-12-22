package com.scwang.smart.refresh.layout.observer

import android.content.Context
import android.os.Looper
import android.view.View
import android.view.View.MeasureSpec.EXACTLY
import android.view.View.MeasureSpec.makeMeasureSpec
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.constant.SpinnerStyle
import com.scwang.smart.refresh.layout.ext.canStartLoadMore
import com.scwang.smart.refresh.layout.ext.canStartRefresh
import com.scwang.smart.refresh.layout.ext.doOnMulti
import com.scwang.smart.refresh.layout.ext.hasNoMoreData
import com.scwang.smart.refresh.layout.ext.isDragging
import com.scwang.smart.refresh.layout.ext.isFullyIdle
import com.scwang.smart.refresh.layout.ext.isIdle
import com.scwang.smart.refresh.layout.ext.isOpening
import com.scwang.smart.refresh.layout.ext.isScheduled
import com.scwang.smart.refresh.layout.simple.SimpleComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class RefreshObserverAndStateExtTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private class TestLayout(context: Context) : SmartRefreshLayout(context) {
        fun invokeAttach() = onAttachedToWindow()
        fun invokeDetach() = onDetachedFromWindow()
        fun invokeMoveSpinnerInfinitely(spinner: Float) = moveSpinnerInfinitely(spinner)
        val enableLoadMoreRaw: Boolean get() = mEnableLoadMore
    }

    private fun createLayout(enableLoadMore: Boolean = true): TestLayout {
        val layout = TestLayout(context)
        val header = object : SimpleComponent(context, null, 0), RefreshHeader {
            override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate
        }
        val footer = object : SimpleComponent(context, null, 0), RefreshFooter {
            override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate
            override fun setNoMoreData(noMoreData: Boolean): Boolean = true
        }
        val content = View(context)
        layout.setRefreshHeader(header, 400, 120)
        layout.setRefreshFooter(footer, 400, 100)
        layout.setRefreshContent(content)
        if (!enableLoadMore) {
            layout.setEnableLoadMore(false)
        }
        layout.invokeAttach()
        layout.measure(makeMeasureSpec(400, EXACTLY), makeMeasureSpec(800, EXACTLY))
        layout.layout(0, 0, 400, 800)
        return layout
    }

    @Test
    fun multipleObserversCoexistWithMultiListener_andDisposeSafelyDuringDispatch() {
        val layout = createLayout()
        val multiStates = mutableListOf<RefreshState>()
        val observerAStates = mutableListOf<RefreshState>()
        val observerBStates = mutableListOf<RefreshState>()

        layout.doOnMulti {
            onStateChanged { _, _, newState -> multiStates.add(newState) }
        }

        lateinit var handleA: RefreshObserverHandle
        handleA = layout.addStateObserver { _, newState ->
            observerAStates.add(newState)
            if (newState === RefreshState.PullDownToRefresh) {
                // 分发过程中同步注销自身（并重复调用验证幂等）
                handleA.dispose()
                handleA.dispose()
            }
        }
        val handleB = layout.addStateObserver { _, newState ->
            observerBStates.add(newState)
        }

        assertTrue(layout.autoRefresh(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)

        // A 在第一次回调后即注销，B 与原有 doOnMulti 均持续收到完整状态流转
        assertEquals(listOf(RefreshState.PullDownToRefresh), observerAStates)
        assertTrue(observerBStates.contains(RefreshState.Refreshing))
        assertEquals(observerBStates, multiStates)

        handleB.dispose()
        layout.finishRefresh(0)
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        // B 已注销不再收到 RefreshFinish/None，doOnMulti 仍正常工作
        assertFalse(observerBStates.contains(RefreshState.RefreshFinish))
        assertTrue(multiStates.contains(RefreshState.None))
    }

    @Test
    fun passiveObservers_doNotAlterAutoFinishOrEnableLoadMore() {
        val layout = TestLayout(context)
        val header = object : SimpleComponent(context, null, 0), RefreshHeader {
            override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate
        }
        val footer = object : SimpleComponent(context, null, 0), RefreshFooter {
            override fun getSpinnerStyle(): SpinnerStyle = SpinnerStyle.Translate
            override fun setNoMoreData(noMoreData: Boolean): Boolean = true
        }
        layout.setRefreshHeader(header, 400, 120)
        layout.setRefreshFooter(footer, 400, 100)
        layout.setRefreshContent(View(context))
        layout.invokeAttach()
        layout.measure(makeMeasureSpec(400, EXACTLY), makeMeasureSpec(800, EXACTLY))
        layout.layout(0, 0, 400, 800)

        val initialEnableLoadMore = layout.enableLoadMoreRaw
        val states = mutableListOf<RefreshState>()
        val snapshots = mutableListOf<RefreshSnapshot>()
        val stateHandle = layout.addStateObserver { _, newState -> states.add(newState) }
        val snapHandle = layout.addSnapshotObserver { snapshots.add(it) }

        // 被动订阅不得自动开启加载更多
        assertEquals(initialEnableLoadMore, layout.enableLoadMoreRaw)
        assertEquals(1, snapshots.size)
        assertTrue(snapshots.first().isFullyIdle)

        // 无业务监听器时，3 秒自动结束刷新路径仍保持原样
        assertTrue(layout.autoRefresh(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.Refreshing, layout.getState())
        shadowOf(Looper.getMainLooper()).idleFor(3600L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())
        assertTrue(layout.isFullyIdle)
        assertTrue(states.contains(RefreshState.Refreshing))
        assertEquals(RefreshState.None, snapshots.last().state)

        // 同样验证无加载监听器时的 2 秒自动结束加载路径
        layout.setEnableLoadMore(true)
        assertTrue(layout.autoLoadMore(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.Loading, layout.getState())
        shadowOf(Looper.getMainLooper()).idleFor(2600L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())

        stateHandle.dispose()
        snapHandle.dispose()
    }

    @Test
    fun statePropertiesAndTryAutoRefreshLoadMore_preventDuplicateTriggersAndTrackSnapshots() {
        val layout = createLayout(enableLoadMore = true)
        val snapshots = mutableListOf<RefreshSnapshot>()
        val handle = layout.addSnapshotObserver { snapshots.add(it) }

        assertTrue(layout.isIdle)
        assertTrue(layout.isFullyIdle)
        assertFalse(layout.isScheduled)
        assertFalse(layout.isDragging)
        assertFalse(layout.isOpening)
        assertFalse(layout.hasNoMoreData)
        assertTrue(layout.canStartRefresh)
        assertTrue(layout.canStartLoadMore)

        // 预约延时 500ms 自动刷新：主状态仍为 None，但 isScheduled=true、isFullyIdle=false
        assertTrue(layout.tryAutoRefresh(delayed = 500, duration = 100))
        assertTrue(layout.isIdle)
        assertTrue(layout.isScheduled)
        assertFalse(layout.isFullyIdle)
        assertFalse(layout.canStartRefresh)
        assertFalse(layout.canStartLoadMore)
        assertTrue(snapshots.last().isScheduled)

        // 预约期间重复触发必须被拒绝
        assertFalse(layout.tryAutoRefresh(delayed = 500, duration = 100))
        assertFalse(layout.tryAutoLoadMore(delayed = 0, duration = 100))

        // 取消预约后立即可重试
        layout.closeHeaderOrFooter()
        assertFalse(layout.isScheduled)
        assertTrue(layout.isFullyIdle)
        assertTrue(layout.canStartRefresh)
        assertTrue(layout.tryAutoRefresh(delayed = 0, duration = 100))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertTrue(layout.isOpening)
        assertFalse(layout.tryAutoRefresh())

        layout.finishRefresh(0)
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertTrue(layout.isFullyIdle)

        // 标记没有更多数据后，hasNoMoreData=true 且 tryAutoLoadMore 返回 false
        layout.setNoMoreData(true)
        assertTrue(layout.hasNoMoreData)
        assertFalse(layout.canStartLoadMore)
        assertFalse(layout.tryAutoLoadMore())
        assertTrue(snapshots.last().hasNoMoreData)

        // 恢复可加载后 tryAutoLoadMore 成功
        layout.resetNoMoreData()
        assertFalse(layout.hasNoMoreData)
        assertTrue(layout.canStartLoadMore)
        assertTrue(layout.tryAutoLoadMore(delayed = 0, duration = 100))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.Loading, layout.getState())

        handle.dispose()
    }

    @Test
    fun bindRequestHandler_enforcesSingleOwnerAndRoundSafeRequestTokens() {
        val parent = FrameLayout(context)
        val layout = createLayout(enableLoadMore = false)
        parent.addView(layout)

        val received = mutableListOf<RefreshRequest>()
        val handle = layout.bindRequestHandler { received.add(it) }

        // 1. 绑定业务请求处理器不得自动开启 mEnableLoadMore
        assertFalse(layout.enableLoadMoreRaw)

        // 2. 重复绑定必须显式抛出 IllegalStateException
        try {
            layout.bindRequestHandler { }
            fail("Expected IllegalStateException when binding duplicate request handler")
        } catch (_: IllegalStateException) {
            // expected
        }

        // 3. animationOnly 不产生请求
        assertTrue(layout.autoRefresh(0, 100, 1f, true))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.Refreshing, layout.getState())
        assertTrue(received.isEmpty())
        layout.finishRefresh(0)
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)

        // 4. 第一轮真实刷新产生 1 个请求，滞后 finish 与重复 finish 均被安全拦截
        assertTrue(layout.autoRefresh(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(1, received.size)
        val req1 = received[0]
        assertTrue(req1.isRefresh)
        assertTrue(req1.isValid)

        // 提前结束第 1 轮并开启第 2 轮
        layout.finishRefresh(0)
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertTrue(layout.autoRefresh(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(2, received.size)
        val req2 = received[1]

        // 过期的 req1 既不能关闭第 2 轮，也不能污染 noMoreData
        assertFalse(req1.isValid)
        assertFalse(req1.finish(success = true, hasMore = false))
        assertFalse(req1.cancel())
        assertEquals(RefreshState.Refreshing, layout.getState())
        assertFalse(layout.hasNoMoreData)

        // req2 失败收尾不应标记 noMoreData，且重复 finish 返回 false
        assertTrue(req2.finish(success = false, hasMore = false))
        assertFalse(req2.finish(success = true, hasMore = false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())
        assertFalse(layout.hasNoMoreData)

        // 5. 自动加载只在延时回调到期后派发 1 次，且期间不触发 2s 默认自动结束
        layout.setEnableLoadMore(true)
        layout.setEnableAutoLoadMore(true)
        layout.setReboundDuration(100)
        layout.invokeMoveSpinnerInfinitely(-60f)
        assertEquals(RefreshState.Loading, layout.getState())
        assertEquals(2, received.size) // 尚未到期不提前发送
        shadowOf(Looper.getMainLooper()).idleFor(150L, TimeUnit.MILLISECONDS)
        assertEquals(3, received.size)
        val loadReq = received[2]
        assertTrue(loadReq.isLoadMore)

        // 移除布局后，旧加载凭证失效
        parent.removeView(layout)
        layout.invokeDetach()
        assertFalse(loadReq.isValid)
        assertFalse(loadReq.finish(success = true, hasMore = false))
        assertFalse(layout.hasNoMoreData)

        // 注销后允许重新绑定
        handle.dispose()
        val handle2 = layout.bindRequestHandler { }
        handle2.dispose()
    }

    @Test
    fun reentrantSnapshotObserver_preservesConsistentLatestSnapshotForAllObservers() {
        val layout = createLayout(enableLoadMore = true)
        var lastSnapshotA: RefreshSnapshot? = null
        var lastSnapshotB: RefreshSnapshot? = null

        val handleA = layout.addSnapshotObserver { snapshot ->
            lastSnapshotA = snapshot
            if (snapshot.hasNoMoreData) {
                layout.setNoMoreData(false)
            }
        }
        val handleB = layout.addSnapshotObserver { snapshot ->
            lastSnapshotB = snapshot
        }

        layout.setNoMoreData(true)

        assertFalse(layout.currentSnapshot().hasNoMoreData)
        assertEquals(layout.currentSnapshot(), lastSnapshotA)
        assertEquals(layout.currentSnapshot(), lastSnapshotB)
        assertFalse(lastSnapshotB!!.hasNoMoreData)

        handleA.dispose()
        handleB.dispose()
    }

    @Test
    fun directionalBindRequestHandler_isolatesDirectionsAndRecoversUnboundAutoLoadMore() {
        val layout = createLayout(enableLoadMore = true)
        val refreshReceived = mutableListOf<RefreshRequest>()
        val loadMoreReceived = mutableListOf<RefreshRequest>()

        // 1. 仅绑定刷新方向时，加载方向保留默认 2s 自动结束，且可独立再绑定加载方向
        val refreshHandle = layout.bindRequestHandler(handleRefresh = true, handleLoadMore = false) {
            refreshReceived.add(it)
        }
        assertTrue(layout.autoLoadMore(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.Loading, layout.getState())
        assertTrue(refreshReceived.isEmpty())
        shadowOf(Looper.getMainLooper()).idleFor(3000L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())

        // 独立绑定加载方向不与刷新方向冲突
        val loadMoreHandle = layout.bindRequestHandler(handleRefresh = false, handleLoadMore = true) {
            loadMoreReceived.add(it)
        }
        // 同方向重复绑定仍抛出 IllegalStateException
        try {
            layout.bindRequestHandler(handleRefresh = false, handleLoadMore = true) { }
            fail("Expected IllegalStateException on duplicate loadMore handler")
        } catch (_: IllegalStateException) {
            // expected
        }
        refreshHandle.dispose()

        // 2. 自动加载在回弹延时派发前解绑处理器，应自动恢复默认 2s 收尾而不永久停留 Loading
        layout.setEnableAutoLoadMore(true)
        layout.setReboundDuration(100)
        layout.invokeMoveSpinnerInfinitely(-60f)
        assertEquals(RefreshState.Loading, layout.getState())
        shadowOf(Looper.getMainLooper()).idleFor(30L, TimeUnit.MILLISECONDS)
        loadMoreHandle.dispose()

        // 延时到期后无人接收，恢复默认 2s 收尾
        shadowOf(Looper.getMainLooper()).idleFor(3000L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())
        assertTrue(loadMoreReceived.isEmpty())
    }

    @Test
    fun reentrantSnapshotNoOpAndFlipFlop_stillDeliverToRemainingObservers() {
        val layout = createLayout(enableLoadMore = true)

        // 1. 前一个观察者重复设置相同值（无实际变化），不得阻断后续观察者接收当前快照
        var idleSeenByB = false
        val handleA = layout.addSnapshotObserver { snapshot ->
            if (snapshot.isFullyIdle) {
                layout.setEnableRefresh(true) // 原本即为 true，属于同值重入
            }
        }
        val handleB = layout.addSnapshotObserver(emitImmediately = false) { snapshot ->
            if (snapshot.isFullyIdle) {
                idleSeenByB = true
            }
        }
        assertTrue(layout.autoRefresh(200, 100, 1f, false))
        assertFalse(layout.isFullyIdle)
        layout.closeHeaderOrFooter()
        assertTrue(layout.isFullyIdle)
        assertTrue(idleSeenByB)
        handleA.dispose()
        handleB.dispose()

        // 2. 前一个观察者同步做 A -> B -> A 翻转，后续观察者仍须收到最终值
        var flippedOnce = false
        var lastB: RefreshSnapshot? = null
        val handleFlipA = layout.addSnapshotObserver(emitImmediately = false) { snapshot ->
            if (!flippedOnce && snapshot.hasNoMoreData) {
                flippedOnce = true
                layout.setNoMoreData(false)
                layout.setNoMoreData(true)
            }
        }
        val handleFlipB = layout.addSnapshotObserver(emitImmediately = false) { snapshot ->
            lastB = snapshot
        }
        layout.setNoMoreData(true)
        assertTrue(layout.currentSnapshot().hasNoMoreData)
        assertEquals(layout.currentSnapshot(), lastB)
        handleFlipA.dispose()
        handleFlipB.dispose()
    }

    @Test
    fun autoLoadMoreDynamicBindingTimings_coverBindInStateCallbackAndLateBind() {
        // 1. 进入 Loading 的回调中绑定处理器，随后在延时期间解绑 -> 必须恢复默认收尾回 None
        run {
            val layout = createLayout(enableLoadMore = true)
            layout.setEnableAutoLoadMore(true)
            layout.setReboundDuration(100)
            var lateHandle: RefreshObserverHandle? = null
            var received = 0
            val stateHandle = layout.addStateObserver { _, newState ->
                if (newState === RefreshState.Loading && lateHandle == null) {
                    lateHandle = layout.bindRequestHandler { received++ }
                }
            }

            layout.invokeMoveSpinnerInfinitely(-60f)
            assertEquals(RefreshState.Loading, layout.getState())
            shadowOf(Looper.getMainLooper()).idleFor(30L, TimeUnit.MILLISECONDS)
            lateHandle!!.dispose()

            shadowOf(Looper.getMainLooper()).idleFor(3500L, TimeUnit.MILLISECONDS)
            assertEquals(0, received)
            assertEquals(RefreshState.None, layout.getState())
            stateHandle.dispose()
        }

        // 2. 自动加载启动时无处理器（预约了框架默认 2s 自动结束），30ms 后动态绑定处理器 ->
        // 延时到期派发有效请求并撤销框架默认 2s 收尾，网络请求不会在 2s 时被提前关闭
        run {
            val layout = createLayout(enableLoadMore = true)
            layout.setEnableAutoLoadMore(true)
            layout.setReboundDuration(100)
            val received = mutableListOf<RefreshRequest>()

            layout.invokeMoveSpinnerInfinitely(-60f)
            assertEquals(RefreshState.Loading, layout.getState())
            shadowOf(Looper.getMainLooper()).idleFor(30L, TimeUnit.MILLISECONDS)

            val handle = layout.bindRequestHandler { received.add(it) }
            shadowOf(Looper.getMainLooper()).idleFor(120L, TimeUnit.MILLISECONDS)
            assertEquals(1, received.size)
            assertTrue(received[0].isValid)

            // 推进超过 2s（共 3.5s），有效请求仍必须保持 Loading，不被框架默认任务提前结束
            shadowOf(Looper.getMainLooper()).idleFor(3500L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Loading, layout.getState())
            assertTrue(received[0].isValid)

            // 业务完成请求后正常回 None
            assertTrue(received[0].finish(success = true, hasMore = true))
            shadowOf(Looper.getMainLooper()).idleFor(450L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            handle.dispose()
        }

        // 3. 业务层主动调用 finishLoadMore(600) 不得被撤销框架默认自动结束时误删
        run {
            val layout = createLayout(enableLoadMore = true)
            layout.setEnableAutoLoadMore(true)
            layout.setReboundDuration(100)
            val received = mutableListOf<RefreshRequest>()

            layout.invokeMoveSpinnerInfinitely(-60f)
            assertEquals(RefreshState.Loading, layout.getState())
            layout.finishLoadMore(600)
            shadowOf(Looper.getMainLooper()).idleFor(30L, TimeUnit.MILLISECONDS)

            val handle = layout.bindRequestHandler { received.add(it) }
            shadowOf(Looper.getMainLooper()).idleFor(120L, TimeUnit.MILLISECONDS)
            assertEquals(1, received.size)

            // 业务主动预约的 600ms 结束仍正常生效
            shadowOf(Looper.getMainLooper()).idleFor(900L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            handle.dispose()
        }
    }

    @Test
    fun registeringNewSnapshotObserverInStateCallback_doesNotDropExistingObserversAndFlipFlopDoesNotLoop() {
        // 1. 回到 None 时在 addStateObserver 内注册新快照观察者（分别覆盖 emitImmediately=true/false），
        // 已有观察者仍须收到最新的 isFullyIdle 快照
        for (emitImmediately in listOf(true, false)) {
            val layout = createLayout(enableLoadMore = true)
            var existingSawIdle = false
            val existingHandle = layout.addSnapshotObserver(emitImmediately = false) { snapshot ->
                if (snapshot.isFullyIdle) {
                    existingSawIdle = true
                }
            }
            var dynamicHandle: RefreshObserverHandle? = null
            val stateHandle = layout.addStateObserver { _, newState ->
                if (newState === RefreshState.None && dynamicHandle == null) {
                    dynamicHandle = layout.addSnapshotObserver(emitImmediately = emitImmediately) { }
                }
            }

            assertTrue(layout.autoRefresh(0, 100, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Refreshing, layout.getState())

            layout.finishRefresh(0)
            shadowOf(Looper.getMainLooper()).idleFor(500L, TimeUnit.MILLISECONDS)
            assertTrue(layout.isFullyIdle)
            assertTrue(existingSawIdle)

            existingHandle.dispose()
            dynamicHandle?.dispose()
            stateHandle.dispose()
        }

        // 2. 回调内同步 A -> B -> A 翻转回到原值时，不得循环重入调用第一个观察者
        val layout = createLayout(enableLoadMore = true)
        var observerACalls = 0
        var lastB: RefreshSnapshot? = null
        val handleA = layout.addSnapshotObserver(emitImmediately = false) { snapshot ->
            observerACalls++
            if (observerACalls <= 32 && snapshot.hasNoMoreData) {
                layout.setNoMoreData(false)
                layout.setNoMoreData(true)
            }
        }
        val handleB = layout.addSnapshotObserver(emitImmediately = false) { snapshot ->
            lastB = snapshot
        }

        layout.setNoMoreData(true)
        assertEquals(1, observerACalls)
        assertTrue(layout.currentSnapshot().hasNoMoreData)
        assertEquals(layout.currentSnapshot(), lastB)

        handleA.dispose()
        handleB.dispose()
    }

    @Test
    fun legacyLoadMoreListenerUnbindingSelfInCallback_preservesScheduledFinishAndNoMoreData() {
        // 1. 普通加载（autoLoadMore -> setStateDirectLoading(true)）
        run {
            val layout = createLayout(enableLoadMore = true)
            layout.setOnLoadMoreListener {
                layout.setOnLoadMoreListener(null)
                layout.finishLoadMore(3500, true, true)
            }

            assertTrue(layout.autoLoadMore(0, 100, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Loading, layout.getState())

            // 2.65s 时不得被框架 2s 默认自动结束提前关闭
            shadowOf(Looper.getMainLooper()).idleFor(2650L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Loading, layout.getState())

            // 3.5s 到期后按业务参数结束并正确写入 noMoreData=true
            shadowOf(Looper.getMainLooper()).idleFor(1500L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertTrue(layout.hasNoMoreData)
        }

        // 2. 自动加载（moveSpinnerInfinitely -> scheduleAutoLoadMore）
        run {
            val layout = createLayout(enableLoadMore = true)
            layout.setEnableAutoLoadMore(true)
            layout.setReboundDuration(100)
            layout.setOnLoadMoreListener {
                layout.setOnLoadMoreListener(null)
                layout.finishLoadMore(3500, true, true)
            }

            layout.invokeMoveSpinnerInfinitely(-60f)
            shadowOf(Looper.getMainLooper()).idleFor(150L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Loading, layout.getState())

            shadowOf(Looper.getMainLooper()).idleFor(2650L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Loading, layout.getState())

            shadowOf(Looper.getMainLooper()).idleFor(1500L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.None, layout.getState())
            assertTrue(layout.hasNoMoreData)
        }
    }
}
