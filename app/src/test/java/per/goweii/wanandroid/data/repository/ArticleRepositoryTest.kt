package per.goweii.wanandroid.data.repository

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
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.FriendLinkDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class ArticleRepositoryTest {

    @Test
    fun `collectArticle success posts ArticleCollectChanged`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val repo = ArticleRepository(fakeWanApi(onCollectArticle = { WanResponse(code = 0) }), bus)
        val events = mutableListOf<AppEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.toList(events) }

        val result = repo.collectArticle(42)

        assertTrue(result is AppResult.Success)
        assertEquals(listOf(AppEvent.ArticleCollectChanged(42L, true)), events)
        job.cancel()
    }

    @Test
    fun `collectArticle with emitEvent=false does not post an event`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val repo = ArticleRepository(fakeWanApi(onCollectArticle = { WanResponse(code = 0) }), bus)
        val events = mutableListOf<AppEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.toList(events) }

        val result = repo.collectArticle(42, emitEvent = false)

        assertTrue(result is AppResult.Success)
        assertTrue(events.isEmpty())
        job.cancel()
    }

    @Test
    fun `uncollectArticle posts collected=false`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val repo = ArticleRepository(fakeWanApi(onUncollectArticle = { WanResponse(code = 0) }), bus)
        val events = mutableListOf<AppEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.toList(events) }

        val result = repo.uncollectArticle(7)

        assertTrue(result is AppResult.Success)
        assertEquals(listOf(AppEvent.ArticleCollectChanged(7L, false)), events)
        job.cancel()
    }

    @Test
    fun `collectArticle failure returns Error and posts no event`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val repo = ArticleRepository(
            fakeWanApi(onCollectArticle = { WanResponse(code = -1, message = "offline") }),
            bus,
        )
        val events = mutableListOf<AppEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.toList(events) }

        val result = repo.collectArticle(42)

        assertTrue(result is AppResult.Error)
        assertEquals("offline", (result as AppResult.Error).message)
        assertTrue(events.isEmpty())
        job.cancel()
    }

    @Test
    fun `shareArticle success posts ArticleShared`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val repo = ArticleRepository(
            fakeWanApi(onShareArticle = { _, _ -> WanResponse(code = 0) }),
            bus,
        )
        val events = mutableListOf<AppEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.toList(events) }

        val result = repo.shareArticle("title", "https://example.com")

        assertTrue(result is AppResult.Success)
        assertEquals(listOf(AppEvent.ArticleShared), events)
        job.cancel()
    }

    @Test
    fun `collectWebsite success posts WebsiteCollectChanged with returned id`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val repo = ArticleRepository(
            fakeWanApi(onCollectWebsite = { name, link -> WanResponse(code = 0, data = FriendLinkDto(id = 99, name = name, link = link)) }),
            bus,
        )
        val events = mutableListOf<AppEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.toList(events) }

        val result = repo.collectWebsite("site", "https://example.com")

        assertTrue(result is AppResult.Success)
        assertEquals(listOf(AppEvent.WebsiteCollectChanged(collectId = 99, collected = true)), events)
        job.cancel()
    }

    @Test
    fun `getSquareArticles maps page dto to domain models`() = runTest {
        val repo = ArticleRepository(
            fakeWanApi(
                onGetSquareArticles = { _, _ ->
                    WanResponse(
                        code = 0,
                        data = PageDto(
                            curPage = 1,
                            datas = listOf(ArticleDto(id = 5, title = "Hello", link = "https://example.com/5")),
                            over = false,
                        ),
                    )
                },
            ),
            FlowEventBus(),
        )

        val result = repo.getSquareArticles(0)

        val page = (result as? AppResult.Success)?.data ?: error("expected success: $result")
        assertEquals(1, page.curPage)
        assertEquals(1, page.data.size)
        assertEquals(5, page.data.first().id)
        assertEquals("Hello", page.data.first().title)
        assertEquals("https://example.com/5", page.data.first().url)
        assertEquals(false, page.over)
    }

    private fun fakeWanApi(
        onCollectArticle: suspend (Int) -> WanResponse<Unit> = { error("Unexpected collectArticle") },
        onUncollectArticle: suspend (Int) -> WanResponse<Unit> = { error("Unexpected uncollectArticle") },
        onShareArticle: suspend (String, String) -> WanResponse<Unit> = { _, _ -> error("Unexpected shareArticle") },
        onCollectWebsite: suspend (String, String) -> WanResponse<FriendLinkDto> = { _, _ -> error("Unexpected collectWebsite") },
        onGetSquareArticles: suspend (Int, Int?) -> WanResponse<PageDto<ArticleDto>> = { _, _ -> error("Unexpected getSquareArticles") },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        when (method.name) {
            "collectArticle" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<Unit>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onCollectArticle as Function2<Int, kotlin.coroutines.Continuation<WanResponse<Unit>>, Any?>
                invokeSuspend.invoke(args[0] as Int, continuation)
            }

            "uncollectArticle" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<Unit>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onUncollectArticle as Function2<Int, kotlin.coroutines.Continuation<WanResponse<Unit>>, Any?>
                invokeSuspend.invoke(args[0] as Int, continuation)
            }

            "shareArticle" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<Unit>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onShareArticle as Function3<String, String, kotlin.coroutines.Continuation<WanResponse<Unit>>, Any?>
                invokeSuspend.invoke(args[0] as String, args[1] as String, continuation)
            }

            "collectWebsite" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<FriendLinkDto>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onCollectWebsite as Function3<String, String, kotlin.coroutines.Continuation<WanResponse<FriendLinkDto>>, Any?>
                invokeSuspend.invoke(args[0] as String, args[1] as String, continuation)
            }

            "getSquareArticles" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<PageDto<ArticleDto>>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onGetSquareArticles as Function3<Int, Int?, kotlin.coroutines.Continuation<WanResponse<PageDto<ArticleDto>>>, Any?>
                invokeSuspend.invoke(args[0] as Int, args[1] as Int?, continuation)
            }

            else -> throw UnsupportedOperationException("Unexpected WanApi call: ${method.name}")
        }
    } as WanApi
}
