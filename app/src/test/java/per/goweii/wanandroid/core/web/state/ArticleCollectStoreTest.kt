package per.goweii.wanandroid.core.web.state

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.FriendLinkDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class ArticleCollectStoreTest {

    private class FakeWanApi : WanApi by unstubbedApi() {
        val collectCalls = mutableListOf<Int>()
        val uncollectCalls = mutableListOf<Int>()
        var deferredCollect: CompletableDeferred<WanResponse<Unit>>? = null
        var nextWebsiteId = 500

        override suspend fun collectArticle(articleId: Int): WanResponse<Unit> {
            collectCalls += articleId
            return deferredCollect?.await() ?: WanResponse(code = 0)
        }

        override suspend fun uncollectArticle(articleId: Int): WanResponse<Unit> {
            uncollectCalls += articleId
            return WanResponse(code = 0)
        }

        override suspend fun collectWebsite(name: String, link: String): WanResponse<FriendLinkDto> =
            WanResponse(data = FriendLinkDto(id = nextWebsiteId++, name = name, link = link), code = 0)

        override suspend fun deleteCollectWebsite(id: Int): WanResponse<Unit> =
            WanResponse(code = 0)
    }

    @Test
    fun accountSwitchAllowsNewUserToSeeCollectedArticleWithoutStaleFalse() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val store = ArticleCollectStore(ArticleRepository(FakeWanApi(), bus), bus, scope)
        try {
            // 用户 A 打开文章 100（已收藏）
            store.seedArticle(100, true)
            val userAObserver = store.observeArticle(100, initialCollected = true)
            assertTrue(userAObserver.first())

            // 用户 A 退出登录：旧观察者立即收敛为未收藏，不回退到旧 Intent 的 initialCollected
            bus.post(AppEvent.AuthStateChanged(isLoggedIn = false))
            assertFalse(userAObserver.first())

            // 用户 B 登录并打开同一篇文章 100（用户 B 也已收藏）
            bus.post(AppEvent.AuthStateChanged(isLoggedIn = true))
            store.seedArticle(100, true)
            val userBObserver = store.observeArticle(100, initialCollected = true)
            assertTrue(userBObserver.first())
            assertTrue(store.isCollected(100, "", fallback = false))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun inFlightCollectBeforeLogoutDoesNotOverwriteLoggedOutState() = runTest {
        val api = FakeWanApi().apply { deferredCollect = CompletableDeferred() }
        val bus = FlowEventBus<AppEvent>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val store = ArticleCollectStore(ArticleRepository(api, bus), bus, scope)
        try {
            val job = launch {
                store.collect(articleId = 42, title = "t", url = "https://example.com/42")
            }
            // 等待网络请求进入在途状态后触发登出
            testScheduler.runCurrent()
            bus.post(AppEvent.AuthStateChanged(isLoggedIn = false))
            api.deferredCollect!!.complete(WanResponse(code = 0))
            job.join()

            assertFalse(store.isCollected(42, "https://example.com/42"))
            assertFalse(store.observeArticle(42, initialCollected = false).first())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun inFlightCollectFromUserADoesNotPolluteUserBAfterAccountSwitch() = runTest {
        val api = FakeWanApi().apply { deferredCollect = CompletableDeferred() }
        val bus = FlowEventBus<AppEvent>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        // Repository 与 Store 共享同一条事件总线，覆盖真实生产中“事件总线回流”路径
        val store = ArticleCollectStore(ArticleRepository(api, bus), bus, scope)
        val emittedCollectEvents = mutableListOf<AppEvent.ArticleCollectChanged>()
        val eventCollector = launch(Dispatchers.Unconfined) {
            bus.observe<AppEvent.ArticleCollectChanged>().collect { emittedCollectEvents += it }
        }
        try {
            // 用户 A 发起收藏文章 42
            val userAJob = launch {
                store.collect(articleId = 42, title = "t", url = "https://example.com/42")
            }
            testScheduler.runCurrent()

            // 用户 A 登出，用户 B 登录并初始化文章 42 为未收藏
            bus.post(AppEvent.AuthStateChanged(isLoggedIn = false))
            bus.post(AppEvent.AuthStateChanged(isLoggedIn = true))
            store.seedArticle(42, false)
            val userBObserver = store.observeArticle(42, initialCollected = false)
            assertFalse(userBObserver.first())

            // 用户 A 之前的收藏请求此时返回成功：不得污染用户 B 状态，也不得向外广播
            api.deferredCollect!!.complete(WanResponse(code = 0))
            userAJob.join()

            assertFalse(store.isCollected(42, "https://example.com/42"))
            assertFalse(userBObserver.first())
            assertTrue(emittedCollectEvents.isEmpty())
        } finally {
            eventCollector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun uncollectWebsiteWithoutValidCollectIdReturnsErrorInsteadOfFakeSuccess() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val store = ArticleCollectStore(ArticleRepository(FakeWanApi(), bus), bus, scope)
        try {
            val result = store.uncollect(
                articleId = -1,
                fallbackCollectId = -1,
                url = "https://example.com/unknown",
            )
            assertTrue(result is AppResult.Error)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun websiteCollectAndUncollectSyncAcrossObservers() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val store = ArticleCollectStore(ArticleRepository(FakeWanApi(), bus), bus, scope)
        try {
            val url = "https://example.com/blog/1"
            val observer = store.observeWebsite(url, initialCollected = false)
            assertFalse(observer.first())

            val collectRes = store.collect(articleId = -1, title = "Blog", url = url)
            assertTrue(collectRes is AppResult.Success)
            assertTrue(observer.first())

            val uncollectRes = store.uncollect(articleId = -1, fallbackCollectId = -1, url = url)
            assertTrue(uncollectRes is AppResult.Success)
            assertFalse(observer.first())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun storeEvictsOldestEntriesBeyondBoundedLimit() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val store = ArticleCollectStore(ArticleRepository(FakeWanApi(), bus), bus, scope)
        try {
            val total = ArticleCollectStore.MAX_TRACKED_ENTRIES + 20
            for (id in 1..total) {
                store.seedArticle(id, true)
            }
            // 最旧的条目已被淘汰，最新条目仍保留
            assertFalse(store.isCollected(1, "", fallback = false))
            assertTrue(store.isCollected(total, "", fallback = false))
            assertEquals(true, store.observeArticle(total, initialCollected = false).first())
        } finally {
            scope.cancel()
        }
    }

    companion object {
        private fun unstubbedApi(): WanApi = Proxy.newProxyInstance(
            WanApi::class.java.classLoader,
            arrayOf(WanApi::class.java),
        ) { _, method, _ ->
            error("Unstubbed WanApi method: ${method.name}")
        } as WanApi
    }
}
