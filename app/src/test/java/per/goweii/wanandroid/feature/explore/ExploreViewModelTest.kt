package per.goweii.wanandroid.feature.explore

import per.goweii.wanandroid.core.config.DailyNewsPlatform
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlinx.serialization.json.JsonPrimitive
import per.goweii.wanandroid.data.remote.api.TrendingApi
import per.goweii.wanandroid.data.remote.dto.trending.TrendingDto
import per.goweii.wanandroid.data.remote.response.TrendingResponse
import per.goweii.wanandroid.data.repository.ExploreRepository
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.feature.explore.viewmodel.ExploreUiEvent
import per.goweii.wanandroid.feature.explore.viewmodel.ExploreViewModel
import java.io.IOException
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial load fetches selected platform once and enters CONTENT`() = runTest {
        val requestedPlatforms = mutableListOf<String>()
        val api = fakeTrendingApi { platform ->
            requestedPlatforms += platform
            TrendingResponse(
                status = "200",
                data = listOf(
                    TrendingDto(
                        title = "  Kotlin 2.2 发布  ",
                        url = " https://juejin.cn/post/1 ",
                        source = "juejin",
                        publishTime = "2026-12-23",
                        rank = 1,
                        score = JsonPrimitive("98.4k"),
                    ),
                    TrendingDto(
                        title = "Compose Multiplatform",
                        url = "https://github.com/jetbrains/compose",
                        source = "github",
                        rank = 2,
                        score = JsonPrimitive(1492),
                    ),
                ),
                msg = "success",
            )
        }
        val viewModel = ExploreViewModel(
            repository = ExploreRepository(api),
            initialPlatform = DailyNewsPlatform.JUEJIN,
        )
        assertEquals(PageViewState.LOADING, viewModel.uiState.value.viewState)

        viewModel.loadInitialIfNeeded()
        viewModel.loadInitialIfNeeded()

        val state = viewModel.uiState.value
        assertEquals(listOf("juejin"), requestedPlatforms)
        assertEquals(PageViewState.CONTENT, state.viewState)
        assertEquals(2, state.items.size)
        assertEquals("Kotlin 2.2 发布", state.items[0].title)
        assertEquals("https://juejin.cn/post/1", state.items[0].url)
        assertEquals(1, state.items[0].rank)
        assertEquals("98.4k", state.items[0].score)
        assertEquals(2, state.items[1].rank)
        assertEquals("1492", state.items[1].score)
        assertNull(state.initialError)
    }

    @Test
    fun `empty response transitions to EMPTY state`() = runTest {
        val api = fakeTrendingApi {
            TrendingResponse(status = "200", data = emptyList(), msg = "success")
        }
        val viewModel = ExploreViewModel(ExploreRepository(api))

        viewModel.loadInitialIfNeeded()

        val state = viewModel.uiState.value
        assertEquals(PageViewState.EMPTY, state.viewState)
        assertTrue(state.hasLoadedOnce)
        assertTrue(state.items.isEmpty())
    }

    @Test
    fun `upstream failure transitions to ERROR and retry recovers to CONTENT`() = runTest {
        var attempt = 0
        val api = fakeTrendingApi {
            attempt++
            when (attempt) {
                1 -> TrendingResponse(status = "500", data = emptyList(), msg = "上游服务异常")
                else -> TrendingResponse(
                    status = "200",
                    data = listOf(
                        TrendingDto(title = "恢复后的热榜", url = "https://example.com/1", source = "juejin"),
                    ),
                    msg = "success",
                )
            }
        }
        val viewModel = ExploreViewModel(ExploreRepository(api))

        viewModel.loadInitialIfNeeded()

        assertEquals(PageViewState.ERROR, viewModel.uiState.value.viewState)
        val event = viewModel.uiEvents.first()
        assertTrue(event is ExploreUiEvent.Error)

        viewModel.retry()

        val recovered = viewModel.uiState.value
        assertEquals(PageViewState.CONTENT, recovered.viewState)
        assertEquals("恢复后的热榜", recovered.items.first().title)
        assertNull(recovered.initialError)
    }

    @Test
    fun `selecting new platform persists change and ignores stale in-flight response`() = runTest {
        val persisted = mutableListOf<DailyNewsPlatform>()
        val juejinGate = CompletableDeferred<TrendingResponse<TrendingDto>>()
        val githubGate = CompletableDeferred<TrendingResponse<TrendingDto>>()
        val api = fakeTrendingApi { platform ->
            when (platform) {
                "juejin" -> juejinGate.await()
                "github" -> githubGate.await()
                else -> error("Unexpected platform: $platform")
            }
        }
        val viewModel = ExploreViewModel(
            repository = ExploreRepository(api),
            initialPlatform = DailyNewsPlatform.JUEJIN,
            onPlatformChanged = { persisted += it },
        )

        viewModel.loadInitialIfNeeded()
        assertEquals(PageViewState.LOADING, viewModel.uiState.value.viewState)

        // 旧平台尚未返回时切换至 GitHub Trending
        viewModel.selectPlatform(DailyNewsPlatform.GITHUB)
        assertEquals(listOf(DailyNewsPlatform.GITHUB), persisted)
        assertEquals(DailyNewsPlatform.GITHUB, viewModel.uiState.value.platform)

        // 旧平台迟到结果不应覆盖新平台状态
        juejinGate.complete(
            TrendingResponse(
                status = "200",
                data = listOf(TrendingDto(title = "旧掘金热榜", url = "https://juejin.cn/stale")),
            ),
        )
        assertEquals(PageViewState.LOADING, viewModel.uiState.value.viewState)
        assertTrue(viewModel.uiState.value.items.isEmpty())

        // 新平台返回后正常渲染
        githubGate.complete(
            TrendingResponse(
                status = "200",
                data = listOf(TrendingDto(title = "GitHub 热门仓库", url = "https://github.com/trending/1")),
            ),
        )
        val state = viewModel.uiState.value
        assertEquals(PageViewState.CONTENT, state.viewState)
        assertEquals(DailyNewsPlatform.GITHUB, state.platform)
        assertEquals(listOf("GitHub 热门仓库"), state.items.map { it.title })
    }

    @Test
    fun `refreshForPageRequest updates items and preserves content on refresh failure`() = runTest {
        var shouldFail = false
        var round = 0
        val api = fakeTrendingApi {
            round++
            if (shouldFail) throw IOException("network error")
            TrendingResponse(
                status = "200",
                data = listOf(
                    TrendingDto(title = "第 $round 轮热榜", url = "https://example.com/$round"),
                ),
            )
        }
        val viewModel = ExploreViewModel(ExploreRepository(api))
        viewModel.loadInitialIfNeeded()
        assertEquals("第 1 轮热榜", viewModel.uiState.value.items.first().title)

        val successResult = viewModel.refreshForPageRequest()
        assertEquals(PageResult.Success(hasMore = false), successResult)
        assertEquals("第 2 轮热榜", viewModel.uiState.value.items.first().title)

        shouldFail = true
        val failureResult = viewModel.refreshForPageRequest()
        assertTrue(failureResult is PageResult.Failure)
        // 已有列表数据时下拉刷新失败应保留原内容并弹错误事件，而非切到全屏错误态
        assertEquals(PageViewState.CONTENT, viewModel.uiState.value.viewState)
        assertEquals("第 2 轮热榜", viewModel.uiState.value.items.first().title)
        assertTrue(viewModel.uiEvents.first() is ExploreUiEvent.Error)
    }

    @Test
    fun `updateEnabledPlatforms updates tabs and switches active only when unchecked`() = runTest {
        val requestedPlatforms = mutableListOf<String>()
        val persistedEnabled = mutableListOf<List<DailyNewsPlatform>>()
        val persistedActive = mutableListOf<DailyNewsPlatform>()
        val api = fakeTrendingApi { platform ->
            requestedPlatforms += platform
            TrendingResponse(
                status = "200",
                data = listOf(
                    TrendingDto(title = "$platform 热榜", url = "https://example.com/$platform"),
                ),
            )
        }
        val viewModel = ExploreViewModel(
            repository = ExploreRepository(api),
            initialPlatform = DailyNewsPlatform.JUEJIN,
            initialEnabledPlatforms = listOf(DailyNewsPlatform.JUEJIN, DailyNewsPlatform.GITHUB, DailyNewsPlatform.V2EX),
            onPlatformChanged = { persistedActive += it },
            onEnabledPlatformsChanged = { persistedEnabled += it },
        )
        viewModel.loadInitialIfNeeded()
        assertEquals(listOf("juejin"), requestedPlatforms)

        // 当前活跃平台仍在勾选列表中：仅更新顶部 Tab，不重新请求当前列表
        viewModel.updateEnabledPlatforms(listOf(DailyNewsPlatform.V2EX, DailyNewsPlatform.JUEJIN))
        assertEquals(listOf(DailyNewsPlatform.JUEJIN, DailyNewsPlatform.V2EX), viewModel.uiState.value.enabledPlatforms)
        assertEquals(DailyNewsPlatform.JUEJIN, viewModel.uiState.value.platform)
        assertEquals(listOf("juejin"), requestedPlatforms)
        assertTrue(persistedActive.isEmpty())

        // 取消勾选当前活跃平台：自动切换至新集合首个平台并加载
        viewModel.updateEnabledPlatforms(listOf(DailyNewsPlatform.GITHUB, DailyNewsPlatform.V2EX))
        assertEquals(listOf(DailyNewsPlatform.GITHUB, DailyNewsPlatform.V2EX), viewModel.uiState.value.enabledPlatforms)
        assertEquals(DailyNewsPlatform.GITHUB, viewModel.uiState.value.platform)
        assertEquals(listOf("juejin", "github"), requestedPlatforms)
        assertEquals(listOf(DailyNewsPlatform.GITHUB), persistedActive)
        assertEquals(2, persistedEnabled.size)

        // 空选择被忽略
        viewModel.updateEnabledPlatforms(emptyList())
        assertEquals(listOf(DailyNewsPlatform.GITHUB, DailyNewsPlatform.V2EX), viewModel.uiState.value.enabledPlatforms)
    }

    @Test
    fun `switching back to cached platform within 3 minutes reuses memory cache and expires after ttl`() = runTest {
        var nowMs = 1_000_000L
        val requestedPlatforms = mutableListOf<String>()
        val api = fakeTrendingApi { platform ->
            requestedPlatforms += platform
            TrendingResponse(
                status = "200",
                data = listOf(
                    TrendingDto(title = "$platform #${requestedPlatforms.size}", url = "https://example.com/$platform"),
                ),
            )
        }
        val viewModel = ExploreViewModel(
            repository = ExploreRepository(api),
            initialPlatform = DailyNewsPlatform.JUEJIN,
            clockMs = { nowMs },
        )

        viewModel.loadInitialIfNeeded()
        assertEquals(listOf("juejin"), requestedPlatforms)

        viewModel.selectPlatform(DailyNewsPlatform.GITHUB)
        assertEquals(listOf("juejin", "github"), requestedPlatforms)

        // 2 分钟后切回掘金：命中 3 分钟缓存，不发新请求且直接展示缓存内容
        nowMs += 2L * 60L * 1000L
        viewModel.selectPlatform(DailyNewsPlatform.JUEJIN)
        assertEquals(listOf("juejin", "github"), requestedPlatforms)
        assertEquals(PageViewState.CONTENT, viewModel.uiState.value.viewState)
        assertEquals(DailyNewsPlatform.JUEJIN, viewModel.uiState.value.itemsPlatform)
        assertEquals("juejin #1", viewModel.uiState.value.items.first().title)

        // 下拉刷新强制绕过缓存
        val refreshResult = viewModel.refreshForPageRequest()
        assertEquals(PageResult.Success(hasMore = false), refreshResult)
        assertEquals(listOf("juejin", "github", "juejin"), requestedPlatforms)
        assertEquals("juejin #3", viewModel.uiState.value.items.first().title)

        // 超过 3 分钟后切回 GitHub：缓存过期，重新请求
        nowMs += ExploreViewModel.DEFAULT_CACHE_TTL_MS + 1_000L
        viewModel.selectPlatform(DailyNewsPlatform.GITHUB)
        assertEquals(listOf("juejin", "github", "juejin", "github"), requestedPlatforms)
        assertEquals("github #4", viewModel.uiState.value.items.first().title)
    }

    @Test
    fun `switching from loaded platform delays loading state to prevent fast-response flicker`() = runTest(testDispatcher) {
        val githubGate = CompletableDeferred<TrendingResponse<TrendingDto>>()
        val api = fakeTrendingApi { platform ->
            when (platform) {
                "juejin" -> TrendingResponse(
                    status = "200",
                    data = listOf(TrendingDto(title = "掘金热榜", url = "https://juejin.cn/post/1")),
                )

                "github" -> githubGate.await()
                else -> error("Unexpected platform: $platform")
            }
        }
        val viewModel = ExploreViewModel(
            repository = ExploreRepository(api),
            initialPlatform = DailyNewsPlatform.JUEJIN,
            loadingDelayMs = 180L,
        )

        viewModel.loadInitialIfNeeded()
        assertEquals(PageViewState.CONTENT, viewModel.uiState.value.viewState)

        // 切换到慢速平台：180ms 内保持 CONTENT 暂留旧列表，不立刻闪白切 LOADING
        viewModel.selectPlatform(DailyNewsPlatform.GITHUB)
        assertEquals(DailyNewsPlatform.GITHUB, viewModel.uiState.value.platform)
        assertEquals(DailyNewsPlatform.JUEJIN, viewModel.uiState.value.itemsPlatform)
        assertEquals(PageViewState.CONTENT, viewModel.uiState.value.viewState)

        // 推进虚拟时钟超过 180ms：仍未返回才切换为 LOADING
        testScheduler.advanceTimeBy(200L)
        testScheduler.runCurrent()
        assertEquals(PageViewState.LOADING, viewModel.uiState.value.viewState)
        assertTrue(viewModel.uiState.value.items.isEmpty())

        // 数据返回后切入新平台 CONTENT
        githubGate.complete(
            TrendingResponse(
                status = "200",
                data = listOf(TrendingDto(title = "GitHub 热榜", url = "https://github.com/a/b")),
            ),
        )
        assertEquals(PageViewState.CONTENT, viewModel.uiState.value.viewState)
        assertEquals(DailyNewsPlatform.GITHUB, viewModel.uiState.value.itemsPlatform)
        assertEquals("GitHub 热榜", viewModel.uiState.value.items.first().title)
    }

    private fun fakeTrendingApi(
        onGetDailyNews: suspend (String) -> TrendingResponse<TrendingDto>,
    ): TrendingApi = Proxy.newProxyInstance(
        TrendingApi::class.java.classLoader,
        arrayOf(TrendingApi::class.java),
    ) { _, method, args ->
        when (method.name) {
            "getDailyNews" -> {
                val platform = args[0] as String
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<TrendingResponse<TrendingDto>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onGetDailyNews as Function2<String, kotlin.coroutines.Continuation<TrendingResponse<TrendingDto>>, Any?>
                invokeSuspend.invoke(platform, continuation)
            }

            else -> throw UnsupportedOperationException("Unexpected TrendingApi call: ${method.name}")
        }
    } as TrendingApi
}
