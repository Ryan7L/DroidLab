//package com.ryan.wanandroid.floweventBus
//
//import kotlinx.coroutines.*
//import kotlinx.coroutines.flow.take
//import kotlinx.coroutines.flow.toList
//import kotlinx.coroutines.test.*
//import org.junit.Assert.*
//import org.junit.Before
//import org.junit.Test
//import java.util.Collections
//
//// ══════════════════════════════════════════════════════════════════════════════
////  FlowEventBusTest.kt — 全功能测试
////
////  覆盖范围：
////  ① 广播事件不丢失（Multicast）
////  ② 粘性事件对迟订阅者可见（Sticky）
////  ③ 单播事件仅被一个消费者消费（Unicast）
////  ④ 优先级调度顺序（Priority）
////  ⑤ 拦截器链：取消 / 修改 / 去重（Interceptor）
////  ⑥ 事件日志追踪（Logger）
////  ⑦ 作用域隔离（Scope）
//// ══════════════════════════════════════════════════════════════════════════════
//
//@OptIn(ExperimentalCoroutinesApi::class)
//class FlowEventBusTest {
//
//    private val testDispatcher = UnconfinedTestDispatcher()
//    private val testScope = TestScope(testDispatcher)
//
//    // ─── 测试用事件类型 ────────────────────────────────────────────────────────
//
//    data class LoginEvent(val userId: String)
//    data class PriceEvent(val price: Double)
//    data class NavEvent(val route: String)
//    data class ConfigEvent(val darkMode: Boolean)
//    data class PaymentEvent(val amount: Double)
//
//    // ═══════════════════════════════════════════════════════════════════════════
//    //  ① 广播事件：不丢失、类型隔离
//    // ═══════════════════════════════════════════════════════════════════════════
//
//    @Test
//    fun `broadcast events are not lost when collector is slower than producer`() =
//        testScope.runTest {
//            val received = mutableListOf<Int>()
//            val job = launch {
//                FlowEventBus.subscribe<Int>().collect { value ->
//                    delay(5)          // 模拟慢处理
//                    received.add(value)
//                }
//            }
//
//            repeat(10) { FlowEventBus.publish(it) }
//            advanceUntilIdle()
//            job.cancel()
//
//            assertEquals("缓冲区保证不丢失", (0 until 10).toList(), received)
//        }
//
//    @Test
//    fun `events are isolated by type`() = testScope.runTest {
//        val logins = mutableListOf<LoginEvent>()
//        val prices = mutableListOf<PriceEvent>()
//
//        val job = launch {
//            launch { FlowEventBus.subscribe<LoginEvent>().take(1).collect { logins.add(it) } }
//            launch { FlowEventBus.subscribe<PriceEvent>().take(1).collect { prices.add(it) } }
//        }
//
//        FlowEventBus.publish(LoginEvent("alice"))
//        FlowEventBus.publish(PriceEvent(99.9))
//        advanceUntilIdle()
//        job.cancel()
//
//        // 类型互不干扰
//        assertEquals(1, logins.size)
//        assertEquals(1, prices.size)
//        assertEquals("alice", logins[0].userId)
//        assertEquals(99.9, prices[0].price, 0.001)
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════════
//    //  ② 粘性事件
//    // ═══════════════════════════════════════════════════════════════════════════
//
//    @Test
//    fun `sticky event is received by late subscriber`() = testScope.runTest {
//        // 先发布粘性事件
//        FlowEventBus.publishSticky(ConfigEvent(darkMode = true))
//
//        // 延迟订阅（模拟页面晚于事件发布而创建）
//        var received: ConfigEvent? = null
//        val job = launch {
//            received = FlowEventBus.subscribeSticky<ConfigEvent>().take(1).toList().firstOrNull()
//        }
//        advanceUntilIdle()
//        job.cancel()
//
//        assertNotNull("迟订阅者应收到最近的粘性事件", received)
//        assertEquals(true, received?.darkMode)
//    }
//
//    @Test
//    fun `non-sticky event is NOT received by late subscriber`() = testScope.runTest {
//        FlowEventBus.publish(LoginEvent("dave"))  // 普通广播，无回放
//
//        val received = mutableListOf<LoginEvent>()
//        val job = launch {
//            FlowEventBus.subscribe<LoginEvent>().take(1).collect { received.add(it) }
//        }
//        advanceTimeBy(200)
//        job.cancel()
//
//        assertTrue("普通事件不应被迟订阅者收到（replay=0）", received.isEmpty())
//    }
//
//    @Test
//    fun `clearSticky prevents late subscriber from receiving old sticky event`() =
//        testScope.runTest {
//            FlowEventBus.publishSticky(ConfigEvent(darkMode = false))
//            // 清除粘性缓存
//            FlowEventBus.clearSticky(ConfigEvent::class)
//
//            var received: ConfigEvent? = null
//            val job = launch {
//                // 设置超时，若 1s 内没收到则认为已清除
//                withTimeoutOrNull(100) {
//                    received = FlowEventBus.subscribeSticky<ConfigEvent>().take(1).toList()
//                        .firstOrNull()
//                }
//            }
//            advanceUntilIdle()
//            job.cancel()
//
//            // clearSticky 后不应再收到旧 ConfigEvent
//            assertNull("粘性事件清除后新订阅者不应收到旧事件", received)
//        }
//
//    // ═══════════════════════════════════════════════════════════════════════════
//    //  ③ 单播事件
//    // ═══════════════════════════════════════════════════════════════════════════
//
//    @Test
//    fun `once event is consumed by exactly one subscriber`() = testScope.runTest {
//        val consumer1 = mutableListOf<NavEvent>()
//        val consumer2 = mutableListOf<NavEvent>()
//
//        val job1 = launch {
//            FlowEventBus.subscribeOnce<NavEvent>().take(1).collect { consumer1.add(it) }
//        }
//        val job2 = launch {
//            FlowEventBus.subscribeOnce<NavEvent>().take(1).collect { consumer2.add(it) }
//        }
//
//        FlowEventBus.publishOnce(NavEvent("/detail/42"))
//        advanceUntilIdle()
//
//        val total = consumer1.size + consumer2.size
//        assertEquals("单播事件仅被消费一次", 1, total)
//
//        job1.cancel(); job2.cancel()
//    }
//
//    @Test
//    fun `multiple once events are not dropped under concurrency`() = testScope.runTest {
//        val received = Collections.synchronizedList(mutableListOf<PriceEvent>())
//
//        val collectJob = launch {
//            FlowEventBus.subscribeOnce<PriceEvent>().take(50).collect { received.add(it) }
//        }
//
//        val publishers = (1..50).map { i ->
//            launch { FlowEventBus.publishOnce(PriceEvent(i.toDouble())) }
//        }
//        publishers.joinAll()
//        advanceUntilIdle()
//        collectJob.cancelAndJoin()
//
//        assertEquals("50 条单播事件不丢失", 50, received.size)
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════════
//    //  ④ 优先级调度
//    // ═══════════════════════════════════════════════════════════════════════════
//
//    @Test
//    fun `higher priority events are dispatched before lower priority ones`() =
//        testScope.runTest {
//            // 注意：优先级测试在真实 PriorityBlockingQueue 下最有意义；
//            // 此处验证不同优先级事件均被正确分发（不丢失）
//            val received = Collections.synchronizedList(mutableListOf<LoginEvent>())
//
//            val job = launch {
//                FlowEventBus.subscribe<LoginEvent>().take(3).collect { received.add(it) }
//            }
//
//            // 低优先级
//            FlowEventBus.publish(LoginEvent("low"), EventPriority.LOW)
//            // 高优先级
//            FlowEventBus.publish(LoginEvent("high"), EventPriority.HIGH)
//            // 普通优先级
//            FlowEventBus.publish(LoginEvent("normal"), EventPriority.NORMAL)
//
//            advanceUntilIdle()
//            job.cancel()
//
//            assertEquals("3 条不同优先级事件均被收到", 3, received.size)
//            // 优先级顺序：HIGH → NORMAL → LOW（实际顺序由 PriorityBlockingQueue 决定）
//            val ids = received.map { it.userId }
//            assertTrue("HIGH 事件应在 LOW 之前到达",
//                ids.indexOf("high") < ids.indexOf("low"))
//        }
//
//    @Test
//    fun `critical priority event is dispatched before normal priority event`() =
//        testScope.runTest {
//            val received = Collections.synchronizedList(mutableListOf<PaymentEvent>())
//
//            val job = launch {
//                FlowEventBus.subscribe<PaymentEvent>().take(2).collect { received.add(it) }
//            }
//
//            // 先加入普通优先级，再加入 CRITICAL
//            FlowEventBus.publish(PaymentEvent(1.0), EventPriority.NORMAL)
//            FlowEventBus.publish(PaymentEvent(999.0), EventPriority.CRITICAL)
//
//            advanceUntilIdle()
//            job.cancel()
//
//            assertEquals(2, received.size)
//            // CRITICAL 的 amount=999 应排在前面
//            assertEquals("CRITICAL 事件先到达", 999.0, received[0].amount, 0.001)
//        }
//
//    // ═══════════════════════════════════════════════════════════════════════════
//    //  ⑤ 拦截器
//    // ═══════════════════════════════════════════════════════════════════════════
//
//    @Test
//    fun `filter interceptor cancels events that fail predicate`() = testScope.runTest {
//        // 注册：只允许 userId 长度 > 3 的登录事件通过
//        val interceptor = FilterInterceptor { envelope ->
//            val login = envelope.payload as? LoginEvent
//            login == null || login.userId.length > 3
//        }
//        FlowEventBus.addInterceptor(interceptor)
//
//        val received = mutableListOf<LoginEvent>()
//        val job = launch {
//            FlowEventBus.subscribe<LoginEvent>().take(1).collect { received.add(it) }
//        }
//
//        FlowEventBus.publish(LoginEvent("ab"))    // 长度 2，应被过滤
//        FlowEventBus.publish(LoginEvent("alice")) // 长度 5，应通过
//
//        advanceUntilIdle()
//        job.cancel()
//        FlowEventBus.removeInterceptor(interceptor)
//
//        assertEquals(1, received.size)
//        assertEquals("alice", received[0].userId)
//    }
//
//    @Test
//    fun `deduplication interceptor drops events within time window`() = testScope.runTest {
//        val dedup = DeduplicationInterceptor(windowMs = 500L)
//        FlowEventBus.addInterceptor(dedup)
//
//        val received = mutableListOf<LoginEvent>()
//        val job = launch {
//            FlowEventBus.subscribe<LoginEvent>().collect { received.add(it) }
//        }
//
//        // 在 500ms 窗口内连续发布 3 次，只有第 1 次通过
//        FlowEventBus.publish(LoginEvent("bob"))
//        FlowEventBus.publish(LoginEvent("bob"))
//        FlowEventBus.publish(LoginEvent("bob"))
//
//        advanceUntilIdle()
//        job.cancel()
//        FlowEventBus.removeInterceptor(dedup)
//
//        assertEquals("去重后只有 1 条通过", 1, received.size)
//    }
//
//    @Test
//    fun `transform interceptor can modify event metadata`() = testScope.runTest {
//        // 将所有 LoginEvent 的 tag 设置为 "auth"
//        val transformer = TransformInterceptor { envelope ->
//            if (envelope.payload is LoginEvent)
//                envelope.copy(tag = "auth", priority = EventPriority.HIGH)
//            else envelope
//        }
//        FlowEventBus.addInterceptor(transformer)
//
//        val envelopes = mutableListOf<EventEnvelope<LoginEvent>>()
//        val job = launch {
//            FlowEventBus.subscribeEnvelope<LoginEvent>().take(1).collect { envelopes.add(it) }
//        }
//
//        FlowEventBus.publish(LoginEvent("charlie")) // 原始无 tag
//
//        advanceUntilIdle()
//        job.cancel()
//        FlowEventBus.removeInterceptor(transformer)
//
//        assertEquals(1, envelopes.size)
//        assertEquals("auth", envelopes[0].tag)
//        assertEquals(EventPriority.HIGH, envelopes[0].priority)
//    }
//
//    @Test
//    fun `rate limit interceptor drops events exceeding limit`() = testScope.runTest {
//        val rateLimit = RateLimitInterceptor(maxPerSecond = 3)
//        FlowEventBus.addInterceptor(rateLimit)
//
//        val received = mutableListOf<PriceEvent>()
//        val job = launch {
//            FlowEventBus.subscribe<PriceEvent>().collect { received.add(it) }
//        }
//
//        // 同一秒内发布 10 条，只有前 3 条通过
//        repeat(10) { FlowEventBus.publish(PriceEvent(it.toDouble())) }
//
//        advanceUntilIdle()
//        job.cancel()
//        FlowEventBus.removeInterceptor(rateLimit)
//
//        assertTrue("限流后不超过 3 条", received.size <= 3)
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════════
//    //  ⑥ 日志追踪
//    // ═══════════════════════════════════════════════════════════════════════════
//
//    @Test
//    fun `logger records publish and deliver actions`() = testScope.runTest {
//        FlowEventBus.logger.reset()
//
//        val job = launch {
//            FlowEventBus.subscribe<LoginEvent>().take(1).collect {}
//        }
//
//        FlowEventBus.publish(LoginEvent("diana"))
//        advanceUntilIdle()
//        job.cancel()
//
//        val entries = FlowEventBus.logger.filterByType(LoginEvent::class)
//        assertTrue("应有 PUBLISH 记录", entries.any { it.action == EventAction.PUBLISH })
//    }
//
//    @Test
//    fun `logger filterByScope returns correct entries`() = testScope.runTest {
//        FlowEventBus.logger.reset()
//
//        val scopeBus = FlowEventBus.scope("test-logger")
//        val job = launch {
//            scopeBus.subscribe<LoginEvent>().take(1).collect {}
//        }
//
//        scopeBus.publish(LoginEvent("eve"))
//        advanceUntilIdle()
//        job.cancel()
//        FlowEventBus.destroyScope("test-logger")
//
//        val scopeEntries = FlowEventBus.logger.filterByScope("test-logger")
//        assertTrue("应有 scope=test-logger 的日志", scopeEntries.isNotEmpty())
//    }
//
//    @Test
//    fun `logger stats tracks cancelled events`() = testScope.runTest {
//        FlowEventBus.logger.reset()
//
//        // 注册一个拦截所有 PriceEvent 的拦截器
//        val blocker = FilterInterceptor { it.payload !is PriceEvent }
//        FlowEventBus.addInterceptor(blocker)
//
//        FlowEventBus.publish(PriceEvent(1.0))
//        FlowEventBus.publish(PriceEvent(2.0))
//        advanceUntilIdle()
//
//        FlowEventBus.removeInterceptor(blocker)
//
//        val stats = FlowEventBus.logger.stats()
//        assertTrue("取消率 > 0", stats.cancelRate > 0.0)
//        assertTrue("取消数 >= 2", stats.totalCancelled >= 2)
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════════
//    //  ⑦ 作用域隔离
//    // ═══════════════════════════════════════════════════════════════════════════
//
//    @Test
//    fun `scoped events do not leak to global bus`() = testScope.runTest {
//        val globalReceived = mutableListOf<LoginEvent>()
//        val scopedReceived = mutableListOf<LoginEvent>()
//
//        val globalJob = launch {
//            FlowEventBus.subscribe<LoginEvent>().take(1).collect { globalReceived.add(it) }
//        }
//        val scopedJob = launch {
//            FlowEventBus.scope("auth").subscribe<LoginEvent>().take(1)
//                .collect { scopedReceived.add(it) }
//        }
//
//        // 只向 "auth" scope 发布
//        FlowEventBus.scope("auth").publish(LoginEvent("frank"))
//        advanceUntilIdle()
//
//        globalJob.cancel(); scopedJob.cancel()
//        FlowEventBus.destroyScope("auth")
//
//        assertTrue("全局总线不应收到 scope 内的事件", globalReceived.isEmpty())
//        assertEquals("scope 订阅者应收到事件", 1, scopedReceived.size)
//    }
//
//    @Test
//    fun `different scopes are isolated from each other`() = testScope.runTest {
//        val scopeAReceived = mutableListOf<LoginEvent>()
//        val scopeBReceived = mutableListOf<LoginEvent>()
//
//        val jobA = launch {
//            FlowEventBus.scope("A").subscribe<LoginEvent>().take(1).collect { scopeAReceived.add(it) }
//        }
//        val jobB = launch {
//            FlowEventBus.scope("B").subscribe<LoginEvent>().take(1).collect { scopeBReceived.add(it) }
//        }
//
//        FlowEventBus.scope("A").publish(LoginEvent("scope-a-user"))
//        advanceUntilIdle()
//
//        jobA.cancel(); jobB.cancel()
//        FlowEventBus.destroyScope("A"); FlowEventBus.destroyScope("B")
//
//        assertEquals(1, scopeAReceived.size)
//        assertTrue("scope B 不应收到 scope A 的事件", scopeBReceived.isEmpty())
//    }
//
//    @Test
//    fun `destroyed scope throws on publish`() = testScope.runTest {
//        val bus = FlowEventBus.scope("disposable")
//        FlowEventBus.destroyScope("disposable")
//
//        var threw = false
//        try {
//            bus.publish(LoginEvent("ghost"))
//        } catch (e: IllegalStateException) {
//            threw = true
//        }
//        assertTrue("销毁后发布应抛出 IllegalStateException", threw)
//    }
//
//    @Test
//    fun `scope interceptor does not affect global bus`() = testScope.runTest {
//        // scope 内注册拦截器，阻止所有事件
//        val blocker = FilterInterceptor { false }
//        val scopeBus = FlowEventBus.scope("blocked-scope")
//        scopeBus.addInterceptor(blocker)
//
//        val globalReceived = mutableListOf<LoginEvent>()
//        val scopeReceived = mutableListOf<LoginEvent>()
//
//        val globalJob = launch {
//            FlowEventBus.subscribe<LoginEvent>().take(1).collect { globalReceived.add(it) }
//        }
//        val scopeJob = launch {
//            scopeBus.subscribe<LoginEvent>().take(1).collect { scopeReceived.add(it) }
//        }
//
//        // 全局发布
//        FlowEventBus.publish(LoginEvent("global-user"))
//        // Scope 发布（会被 scope 拦截器阻止）
//        scopeBus.publish(LoginEvent("scope-user"))
//
//        advanceUntilIdle()
//        globalJob.cancel(); scopeJob.cancel()
//        FlowEventBus.destroyScope("blocked-scope")
//
//        assertEquals("全局事件不受 scope 拦截器影响", 1, globalReceived.size)
//        assertTrue("scope 内事件被拦截器阻止", scopeReceived.isEmpty())
//    }
//}