package com.scwang.smart.refresh.layout.ktx

import android.content.Context
import android.os.Looper
import android.view.View
import android.view.View.MeasureSpec.EXACTLY
import android.view.View.MeasureSpec.makeMeasureSpec
import android.widget.FrameLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.constant.SpinnerStyle
import com.scwang.smart.refresh.layout.ext.doOnMulti
import com.scwang.smart.refresh.layout.ext.hasNoMoreData
import com.scwang.smart.refresh.layout.ext.isFullyIdle
import com.scwang.smart.refresh.layout.observer.RefreshRequest
import com.scwang.smart.refresh.layout.observer.RefreshSnapshot
import com.scwang.smart.refresh.layout.simple.SimpleComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
class RefreshLayoutKtxTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private class TestLayout(context: Context) : SmartRefreshLayout(context) {
        fun invokeAttach() = onAttachedToWindow()
        fun invokeDetach() = onDetachedFromWindow()
        fun invokeMoveSpinnerInfinitely(spinner: Float) = moveSpinnerInfinitely(spinner)
        val enableLoadMoreRaw: Boolean get() = mEnableLoadMore
    }

    private class FakeLifecycleOwner(
        initialState: Lifecycle.State = Lifecycle.State.RESUMED,
    ) : LifecycleOwner {
        private val registry = LifecycleRegistry(this).apply {
            currentState = initialState
        }

        override val lifecycle: Lifecycle get() = registry

        fun moveTo(state: Lifecycle.State) {
            registry.currentState = state
        }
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
        layout.setRefreshHeader(header, 400, 120)
        layout.setRefreshFooter(footer, 400, 100)
        layout.setRefreshContent(View(context))
        if (!enableLoadMore) {
            layout.setEnableLoadMore(false)
        }
        layout.invokeAttach()
        layout.measure(makeMeasureSpec(400, EXACTLY), makeMeasureSpec(800, EXACTLY))
        layout.layout(0, 0, 400, 800)
        return layout
    }

    @Test
    fun snapshotsAndStateFlow_emitInitialValueDeduplicateAndCoexistWithMultiListener() {
        val layout = createLayout(enableLoadMore = false)
        val multiStates = mutableListOf<RefreshState>()
        layout.doOnMulti {
            onStateChanged { _, _, newState -> multiStates.add(newState) }
        }

        val scopeA = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val scopeB = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val snapsA = mutableListOf<RefreshSnapshot>()
        val statesB = mutableListOf<RefreshState>()

        scopeA.launch { layout.snapshots().collect { snapsA.add(it) } }
        scopeB.launch { layout.stateFlow().collect { statesB.add(it) } }
        shadowOf(Looper.getMainLooper()).idle()

        // 订阅立即获得当前值，且不开启 mEnableLoadMore
        assertFalse(layout.enableLoadMoreRaw)
        assertEquals(1, snapsA.size)
        assertTrue(snapsA.first().isFullyIdle)
        assertEquals(listOf(RefreshState.None), statesB)

        // 预约延时刷新时，snapshots 立即反映 isScheduled=true
        assertTrue(layout.autoRefresh(400, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(snapsA.last().isScheduled)
        assertFalse(snapsA.last().canStartRefresh)

        // 取消 A，B 与原有 doOnMulti 均不受影响
        scopeA.cancel()
        shadowOf(Looper.getMainLooper()).idleFor(600L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.Refreshing, layout.getState())
        assertTrue(statesB.contains(RefreshState.Refreshing))
        assertTrue(multiStates.contains(RefreshState.Refreshing))

        scopeB.cancel()
    }

    @Test
    fun requestsFlow_singleConsumerNoReplayAndRespectsAnimationOnlyAndAutoLoadMore() {
        val layout = createLayout(enableLoadMore = true)
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val received = mutableListOf<RefreshRequest>()
        var duplicateError: Throwable? = null

        scope1.launch { layout.requests().collect { received.add(it) } }
        shadowOf(Looper.getMainLooper()).idle()

        // 第二个并发收集者被显式拒绝
        scope2.launch {
            try {
                layout.requests().first()
            } catch (t: Throwable) {
                duplicateError = t
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(duplicateError is IllegalStateException)

        // animationOnly 不发送请求
        assertTrue(layout.autoRefresh(0, 100, 1f, true))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertTrue(received.isEmpty())
        layout.finishRefresh(0)
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)

        // 自动加载仅在延时到期后发送一次
        layout.setEnableAutoLoadMore(true)
        layout.setReboundDuration(100)
        layout.invokeMoveSpinnerInfinitely(-60f)
        assertTrue(received.isEmpty())
        shadowOf(Looper.getMainLooper()).idleFor(150L, TimeUnit.MILLISECONDS)
        assertEquals(1, received.size)
        assertTrue(received[0].isLoadMore)
        assertTrue(received[0].finish(success = true, hasMore = true))
        shadowOf(Looper.getMainLooper()).idleFor(450L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())

        // 取消后重新收集，不重放历史请求
        scope1.cancel()
        shadowOf(Looper.getMainLooper()).idle()
        val recollected = mutableListOf<RefreshRequest>()
        val scope3 = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope3.launch { layout.requests().collect { recollected.add(it) } }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(recollected.isEmpty())
        scope3.cancel()
        scope2.cancel()
    }

    @Test
    fun awaitIdleAndAwaitState_handleImmediateCompletionDetachAndCancellation() {
        val parent = FrameLayout(context)
        val layout = createLayout(enableLoadMore = true)
        parent.addView(layout)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        // 1. 已完全空闲时 awaitIdle 立即返回
        var idleDone = false
        scope.launch {
            layout.awaitIdle()
            idleDone = true
        }
        assertTrue(idleDone)

        // 2. 预约与刷新期间挂起，完全收起后恢复
        idleDone = false
        var refreshReached = false
        assertTrue(layout.autoRefresh(200, 100, 1f, false))
        scope.launch {
            layout.awaitRefresh()
            refreshReached = true
        }
        scope.launch {
            layout.awaitIdle()
            idleDone = true
        }
        assertFalse(idleDone)
        assertFalse(refreshReached)

        shadowOf(Looper.getMainLooper()).idleFor(450L, TimeUnit.MILLISECONDS)
        assertTrue(refreshReached)
        assertFalse(idleDone)

        layout.finishRefresh(0)
        shadowOf(Looper.getMainLooper()).idleFor(450L, TimeUnit.MILLISECONDS)
        assertTrue(layout.isFullyIdle)
        assertTrue(idleDone)

        // 3. 等待期间脱离窗口：awaitIdle 正常唤醒完成，awaitState(Loading) 以 CancellationException 结束不永久挂起
        var detachedIdleDone = false
        var detachedLoadCancelled = false
        assertTrue(layout.autoRefresh(300, 100, 1f, false))
        scope.launch {
            layout.awaitIdle()
            detachedIdleDone = true
        }
        scope.launch {
            try {
                layout.awaitLoadMore()
            } catch (_: CancellationException) {
                detachedLoadCancelled = true
            }
        }
        assertFalse(detachedIdleDone)
        assertFalse(detachedLoadCancelled)

        parent.removeView(layout)
        layout.invokeDetach()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(detachedIdleDone)
        assertTrue(detachedLoadCancelled)

        scope.cancel()
    }

    @Test
    fun bindPageRequests_handlesSuccessFailureStaleResponseCancellationAndLifecycle() {
        val parent = FrameLayout(context)
        val layout = createLayout(enableLoadMore = true)
        parent.addView(layout)
        val owner = FakeLifecycleOwner(Lifecycle.State.RESUMED)

        val deferredQueue = ArrayDeque<CompletableDeferred<PageResult>>()
        val requestDirections = mutableListOf<Boolean>()
        var cancelledCount = 0

        val binding = layout.bindPageRequests(owner) { req ->
            requestDirections.add(req.isRefresh)
            val deferred = deferredQueue.removeFirst()
            try {
                deferred.await()
            } catch (e: CancellationException) {
                cancelledCount++
                throw e
            }
        }

        // 1. 重复绑定被显式拒绝
        try {
            layout.bindPageRequests(owner) { PageResult.Success() }
            fail("Expected IllegalStateException on duplicate bindPageRequests")
        } catch (_: IllegalStateException) {
            // expected
        }

        // 2. 第一轮刷新挂起，随后提前结束并启动第二轮；第一轮迟到结果不得关闭第二轮或污染 noMoreData
        val round1Deferred = CompletableDeferred<PageResult>()
        val round2Deferred = CompletableDeferred<PageResult>()
        deferredQueue.addLast(round1Deferred)
        deferredQueue.addLast(round2Deferred)

        assertTrue(layout.autoRefresh(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.Refreshing, layout.getState())
        assertEquals(listOf(true), requestDirections)

        // 手动提前结束第 1 轮（模拟外部打断），再开启第 2 轮
        layout.finishRefresh(0)
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())

        assertTrue(layout.autoRefresh(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.Refreshing, layout.getState())
        assertEquals(listOf(true, true), requestDirections)

        // 第一轮返回带 hasMore=false 的迟到结果，必须被彻底忽略
        round1Deferred.complete(PageResult.Success(hasMore = false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.Refreshing, layout.getState())
        assertFalse(layout.hasNoMoreData)

        // 第二轮失败结束，不应误标没有更多数据
        round2Deferred.complete(PageResult.Failure(IllegalStateException("network")))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())
        assertFalse(layout.hasNoMoreData)

        // 3. 页面 STOPPED -> STARTED 不重放请求
        owner.moveTo(Lifecycle.State.CREATED)
        owner.moveTo(Lifecycle.State.STARTED)
        owner.moveTo(Lifecycle.State.RESUMED)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(2, requestDirections.size)

        // 4. 加载更多成功且 hasMore=false，正确标记没有更多数据
        val loadDeferred = CompletableDeferred<PageResult>()
        deferredQueue.addLast(loadDeferred)
        assertTrue(layout.autoLoadMore(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.Loading, layout.getState())
        loadDeferred.complete(PageResult.Success(hasMore = false))
        shadowOf(Looper.getMainLooper()).idleFor(450L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())
        assertTrue(layout.hasNoMoreData)

        // 5. 在途刷新期间脱离布局再重挂载：旧协程取消且传播 CancellationException，重挂载后仍可发起新一轮
        val detachDeferred = CompletableDeferred<PageResult>()
        deferredQueue.addLast(detachDeferred)
        assertTrue(layout.autoRefresh(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        val cancelledBeforeDetach = cancelledCount
        parent.removeView(layout)
        layout.invokeDetach()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(cancelledBeforeDetach + 1, cancelledCount)
        assertEquals(RefreshState.None, layout.getState())

        // 重挂载后发起刷新并由页面 DESTROYED 自动解绑
        parent.addView(layout)
        layout.invokeAttach()
        val destroyDeferred = CompletableDeferred<PageResult>()
        deferredQueue.addLast(destroyDeferred)
        assertTrue(layout.autoRefresh(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        val cancelledBeforeDestroy = cancelledCount
        owner.moveTo(Lifecycle.State.DESTROYED)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(cancelledBeforeDestroy + 1, cancelledCount)

        // DESTROYED 已自动释放绑定，允许新 LifecycleOwner 重新绑定
        val owner2 = FakeLifecycleOwner(Lifecycle.State.RESUMED)
        val binding2 = layout.bindPageRequests(owner2) { PageResult.Success() }
        binding2.dispose()
        binding.dispose()
    }

    @Test
    fun directionalFlows_preserveOppositeDirectionAutoFinishAndAllowFirstOwnership() {
        val layout = createLayout(enableLoadMore = true)

        // 1. 仅订阅 refreshRequests()：触发 autoLoadMore 不被拦截，5.5s 内自动结束回 None
        val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val refreshReqs = mutableListOf<RefreshRequest>()
        refreshScope.launch { layout.refreshRequests().collect { refreshReqs.add(it) } }
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(layout.autoLoadMore(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(5500L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())
        assertTrue(refreshReqs.isEmpty())

        // 同时并发订阅 loadMoreRequests() 不冲突，两者各管各的方向
        val loadMoreScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val loadMoreReqs = mutableListOf<RefreshRequest>()
        loadMoreScope.launch { layout.loadMoreRequests().collect { loadMoreReqs.add(it) } }
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(layout.autoRefresh(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(1, refreshReqs.size)
        assertTrue(loadMoreReqs.isEmpty())
        assertTrue(refreshReqs[0].finish(success = true, hasMore = true))
        shadowOf(Looper.getMainLooper()).idleFor(450L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())

        // 取消刷新方向，仅留 loadMoreRequests()：触发 autoRefresh 应走默认 3s 自动结束回 None
        refreshScope.cancel()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(layout.autoRefresh(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(5500L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())
        assertTrue(loadMoreReqs.isEmpty())
        loadMoreScope.cancel()
        shadowOf(Looper.getMainLooper()).idle()

        // 2. requests().first() 取出凭证后 Flow 结束，调用方仍可正常收尾该请求
        val firstScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        var capturedRequest: RefreshRequest? = null
        firstScope.launch {
            capturedRequest = layout.requests().first()
        }
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(layout.autoRefresh(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertTrue(capturedRequest != null)
        assertTrue(capturedRequest!!.isValid)
        assertTrue(capturedRequest!!.finish(success = true, hasMore = true))
        shadowOf(Looper.getMainLooper()).idleFor(450L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.None, layout.getState())
        firstScope.cancel()
    }

    @Test
    fun autoLoadMoreUnboundBeforeDelayedDispatch_recoversToNoneForBothFlowAndLifecycleBinding() {
        // 1. 自动加载延时分发前取消 requests() 收集（布局保持挂载）
        run {
            val layout = createLayout(enableLoadMore = true)
            layout.setEnableAutoLoadMore(true)
            layout.setReboundDuration(100)

            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            val received = mutableListOf<RefreshRequest>()
            scope.launch { layout.requests().collect { received.add(it) } }
            shadowOf(Looper.getMainLooper()).idle()

            layout.invokeMoveSpinnerInfinitely(-60f)
            assertEquals(RefreshState.Loading, layout.getState())
            shadowOf(Looper.getMainLooper()).idleFor(30L, TimeUnit.MILLISECONDS)

            scope.cancel()
            shadowOf(Looper.getMainLooper()).idleFor(5500L, TimeUnit.MILLISECONDS)
            assertTrue(received.isEmpty())
            assertEquals(RefreshState.None, layout.getState())
        }

        // 2. 自动加载延时分发前销毁 LifecycleOwner（布局保持挂载）
        run {
            val layout = createLayout(enableLoadMore = true)
            layout.setEnableAutoLoadMore(true)
            layout.setReboundDuration(100)
            val owner = FakeLifecycleOwner(Lifecycle.State.RESUMED)
            var handledCount = 0
            layout.bindPageRequests(owner) {
                handledCount++
                PageResult.Success()
            }

            layout.invokeMoveSpinnerInfinitely(-60f)
            assertEquals(RefreshState.Loading, layout.getState())
            shadowOf(Looper.getMainLooper()).idleFor(30L, TimeUnit.MILLISECONDS)

            owner.moveTo(Lifecycle.State.DESTROYED)
            shadowOf(Looper.getMainLooper()).idleFor(5500L, TimeUnit.MILLISECONDS)
            assertEquals(0, handledCount)
            assertEquals(RefreshState.None, layout.getState())
        }
    }

    @Test
    fun awaitIdle_resumesWhenEarlierSnapshotObserverReentersWithSameValue() {
        val layout = createLayout(enableLoadMore = true)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        // 先注册一个会在 isFullyIdle 时重复设置相同开关值的观察者
        val earlierHandle = layout.addSnapshotObserver { snapshot ->
            if (snapshot.isFullyIdle) {
                layout.setEnableRefresh(true)
            }
        }

        assertTrue(layout.autoRefresh(0, 100, 1f, false))
        shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
        assertEquals(RefreshState.Refreshing, layout.getState())

        var idleResumed = false
        scope.launch {
            layout.awaitIdle()
            idleResumed = true
        }
        assertFalse(idleResumed)

        layout.finishRefresh(0)
        shadowOf(Looper.getMainLooper()).idleFor(500L, TimeUnit.MILLISECONDS)
        assertTrue(layout.isFullyIdle)
        assertTrue(idleResumed)

        earlierHandle.dispose()
        scope.cancel()
    }

    @Test
    fun awaitIdle_resumesWhenNewSnapshotObserverRegisteredInStateCallbackOnNone() {
        for (emitImmediately in listOf(true, false)) {
            val layout = createLayout(enableLoadMore = true)
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

            var dynamicHandle: com.scwang.smart.refresh.layout.observer.RefreshObserverHandle? = null
            val stateHandle = layout.addStateObserver { _, newState ->
                if (newState === RefreshState.None && dynamicHandle == null) {
                    dynamicHandle = layout.addSnapshotObserver(emitImmediately = emitImmediately) { }
                }
            }

            assertTrue(layout.autoRefresh(0, 100, 1f, false))
            shadowOf(Looper.getMainLooper()).idleFor(400L, TimeUnit.MILLISECONDS)
            assertEquals(RefreshState.Refreshing, layout.getState())

            var idleResumed = false
            scope.launch {
                layout.awaitIdle()
                idleResumed = true
            }
            assertFalse(idleResumed)

            layout.finishRefresh(0)
            shadowOf(Looper.getMainLooper()).idleFor(500L, TimeUnit.MILLISECONDS)
            assertTrue(layout.isFullyIdle)
            assertTrue(idleResumed)

            stateHandle.dispose()
            dynamicHandle?.dispose()
            scope.cancel()
        }
    }
}
