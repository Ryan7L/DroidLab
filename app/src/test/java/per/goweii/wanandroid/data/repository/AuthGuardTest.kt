package per.goweii.wanandroid.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.remote.dto.wan.AuthDto
import per.goweii.wanandroid.testing.StubWanApi
import per.goweii.wanandroid.testing.createSignedInTestAuthManager
import per.goweii.wanandroid.testing.createTestAuthManager

@OptIn(ExperimentalCoroutinesApi::class)
class AuthGuardTest {

    @Test
    fun `old requests cannot expire a new login even for the same user`() = runTest {
        val finishLogin = CompletableDeferred<Unit>()
        val finishRequest = CompletableDeferred<Unit>()
        val api = object : StubWanApi() {
            override suspend fun login(username: String, password: String): WanResponse<AuthDto> {
                finishLogin.await()
                return WanResponse(code = 0, data = AuthDto(id = 7, username = username))
            }

            override suspend fun collectArticle(articleId: Int): WanResponse<Unit> {
                finishRequest.await()
                return WanResponse(code = WanResponse.AUTH_EXPIRED_CODE)
            }
        }
        val manager = createSignedInTestAuthManager(api, FlowEventBus())
        val repo = ArticleRepository(api, expiryHandlerForRequest = manager::expiryHandlerForRequest)
        val oldRequest = async(start = CoroutineStart.UNDISPATCHED) { repo.collectArticle(1) }
        val login = async(start = CoroutineStart.UNDISPATCHED) { manager.login("alice", "123456") }
        val queued = async(start = CoroutineStart.UNDISPATCHED) { manager.handleAuthExpired() }
        finishLogin.complete(Unit)
        assertTrue(login.await() is AppResult.Success)
        queued.await()
        finishRequest.complete(Unit)
        assertTrue(oldRequest.await() is AppResult.Error)
        assertTrue(manager.isLoggedIn)
        assertTrue(!manager.consumeSessionExpiredRedirect())
        assertTrue(repo.collectArticle(2) is AppResult.Error)
        assertTrue(manager.consumeSessionExpiredRedirect())
    }

    @Test
    fun `runAuthedDataCall returns Error on null data without triggering auth expiry`() = runTest {
        var expiredCalls = 0
        val result = runAuthedDataCall<String, String>(
            onAuthExpired = { expiredCalls++ },
            request = { WanResponse(code = 0, data = null, message = "") },
            transform = { it },
        )
        assertTrue(result is AppResult.Error)
        assertEquals(0, expiredCalls)
    }

    @Test
    fun `runAuthedDataCall returns Error on normal failure without triggering auth expiry`() = runTest {
        var expiredCalls = 0
        val result = runAuthedDataCall<String, String>(
            onAuthExpired = { expiredCalls++ },
            request = { WanResponse(code = -1, data = null, message = "biz error") },
            transform = { it },
        )
        assertTrue(result is AppResult.Error)
        assertEquals("biz error", (result as AppResult.Error).message)
        assertEquals(0, expiredCalls)
    }

    @Test
    fun `runAuthedUnitCall triggers auth expiry on -1001`() = runTest {
        val expiredMessages = mutableListOf<String>()
        val result = runAuthedUnitCall(
            onAuthExpired = { expiredMessages += it },
            request = { WanResponse(code = WanResponse.AUTH_EXPIRED_CODE, message = "请先登录！") },
        )
        assertTrue(result is AppResult.Error)
        assertEquals(listOf("请先登录！"), expiredMessages)
    }

    @Test
    fun `cancelled authed call rethrows CancellationException and skips onAuthExpired`() = runTest {
        val gate = CompletableDeferred<WanResponse<Unit>>()
        var expiredCalls = 0
        var caughtCancel = false

        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            try {
                runAuthedUnitCall(
                    onAuthExpired = { expiredCalls++ },
                    request = { gate.await() },
                )
            } catch (_: CancellationException) {
                caughtCancel = true
            }
        }
        job.cancel()
        gate.complete(WanResponse(code = WanResponse.AUTH_EXPIRED_CODE, message = "expired"))

        assertTrue(caughtCancel)
        assertEquals(0, expiredCalls)
    }

    @Test
    fun `ArticleRepository and CollectionRepository share deleteCollectWebsite expiry handling and single event`() =
        runTest {
            val bus = FlowEventBus<AppEvent>()
            val expiredMessages = mutableListOf<String>()
            var responseCode = 0
            val api = object : StubWanApi() {
                override suspend fun deleteCollectWebsite(id: Int): WanResponse<Unit> =
                    WanResponse(code = responseCode, message = "login required")
            }

            val articleRepo = ArticleRepository(
                wanApi = api,
                eventBus = bus,
                expiryHandlerForRequest = { { expiredMessages += it } },
            )
            val authManager = createTestAuthManager(api, bus)
            val collectionRepo = CollectionRepository(
                authManager = authManager,
                wanApi = api,
                eventBus = bus,
                articleRepository = articleRepo,
            )

            val events = mutableListOf<AppEvent>()
            val collector = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.toList(events) }

            assertTrue(collectionRepo.deleteCollectWebsite(42) is AppResult.Success)
            assertEquals(listOf(AppEvent.WebsiteCollectChanged(collectId = 42, collected = false)), events)

            responseCode = WanResponse.AUTH_EXPIRED_CODE
            assertTrue(articleRepo.uncollectWebsite(42) is AppResult.Error)
            assertTrue(collectionRepo.deleteCollectWebsite(42) is AppResult.Error)
            assertEquals(listOf("login required", "login required"), expiredMessages)
            assertEquals(1, events.size)

            collector.cancel()
        }
}
