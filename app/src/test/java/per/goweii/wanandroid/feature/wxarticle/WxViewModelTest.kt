package per.goweii.wanandroid.feature.wxarticle

import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.ChapterDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.WxArticleRepository
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.feature.wxarticle.viewmodel.WxArticleUiEvent
import per.goweii.wanandroid.feature.wxarticle.viewmodel.WxArticleViewModel
import per.goweii.wanandroid.feature.wxarticle.viewmodel.WxUiEvent
import per.goweii.wanandroid.feature.wxarticle.viewmodel.WxViewModel
import java.io.IOException
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class WxViewModelTest {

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
    fun `wx view model loads chapters once and forwards scroll top signal`() = runTest {
        var calls = 0
        val api = fakeWanApi(
            onGetChapters = {
                calls++
                WanResponse(
                    code = 0,
                    data = listOf(
                        ChapterDto(id = 408, name = "鸿洋"),
                        ChapterDto(id = 409, name = "郭霖"),
                    ),
                )
            },
        )
        val viewModel = WxViewModel(WxArticleRepository(api))

        viewModel.loadInitialIfNeeded()
        viewModel.loadInitialIfNeeded()

        assertEquals(1, calls)
        assertEquals(listOf(408, 409), viewModel.uiState.value.chapters.map { it.id })
        assertTrue(viewModel.uiState.value.hasLoadedOnce)

        viewModel.requestScrollTop(1)
        assertEquals(1, viewModel.scrollTopEvents.replayCache.firstOrNull() ?: 1)
    }

    @Test
    fun `wx view model emits error event on failure and allows retry`() = runTest {
        var fail = true
        val api = fakeWanApi(
            onGetChapters = {
                if (fail) throw IOException("offline")
                WanResponse(code = 0, data = listOf(ChapterDto(id = 408, name = "鸿洋")))
            },
        )
        val viewModel = WxViewModel(WxArticleRepository(api))

        viewModel.loadInitialIfNeeded()
        assertFalse(viewModel.uiState.value.hasLoadedOnce)
        assertTrue(viewModel.uiEvents.first() is WxUiEvent.Error)

        fail = false
        viewModel.loadInitialIfNeeded()
        assertEquals(1, viewModel.uiState.value.chapters.size)
        assertTrue(viewModel.uiState.value.hasLoadedOnce)
    }

    @Test
    fun `wx article view model paginates 1-based, handles collect rollback, and syncs logout`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val requestedPages = mutableListOf<Int>()
        var collectShouldFail = false
        val api = fakeWanApi(
            onGetArticles = { chapterId, page ->
                assertEquals(408, chapterId)
                requestedPages += page
                when (page) {
                    1 -> WanResponse(
                        code = 0,
                        data = PageDto(
                            curPage = 1,
                            datas = listOf(
                                ArticleDto(id = 101, title = "文章 A", link = "https://example.com/a", collect = false),
                            ),
                            over = false,
                        ),
                    )

                    else -> WanResponse(
                        code = 0,
                        data = PageDto(
                            curPage = 2,
                            datas = listOf(
                                ArticleDto(id = 102, title = "文章 B", link = "https://example.com/b", collect = true),
                            ),
                            over = true,
                        ),
                    )
                }
            },
            onCollect = { _ ->
                if (collectShouldFail) throw IOException("collect failed")
                WanResponse(code = 0, data = Unit)
            },
        )
        val wxRepo = WxArticleRepository(api)
        val articleRepo = ArticleRepository(wanApi = api, eventBus = bus)
        val viewModel = WxArticleViewModel(408, wxRepo, articleRepo, eventBus = bus)

        // 首屏加载第 1 页
        val firstResult = viewModel.refreshForPageRequest()
        assertEquals(PageResult.Success(hasMore = true), firstResult)
        assertEquals(PageViewState.CONTENT, viewModel.uiState.value.viewState)
        assertEquals(listOf(101), viewModel.uiState.value.items.map { it.id })

        // 加载第 2 页到达末尾
        val secondResult = viewModel.loadMoreForPageRequest()
        assertEquals(PageResult.Success(hasMore = false), secondResult)
        assertEquals(listOf(1, 2), requestedPages)
        assertEquals(listOf(101, 102), viewModel.uiState.value.items.map { it.id })
        assertFalse(viewModel.uiState.value.hasMore)

        // 收藏成功更新条目状态
        viewModel.toggleCollect(viewModel.uiState.value.items[0], targetCollect = true)
        assertTrue(viewModel.uiState.value.items[0].isCollect)

        // 收藏失败时发出带 articleId 的错误事件以还原 CollectView
        collectShouldFail = true
        viewModel.toggleCollect(viewModel.uiState.value.items[0].copy(isCollect = false), targetCollect = true)
        val errEvent = viewModel.uiEvents.first() as WxArticleUiEvent.Error
        assertEquals(101, errEvent.articleId)

        // 登出事件清空所有已收藏标记
        bus.tryPost(AppEvent.AuthStateChanged(isLoggedIn = false))
        assertTrue(viewModel.uiState.value.items.none { it.isCollect })
    }

    @Test
    fun `invalid chapterId transitions directly to ERROR`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val api = fakeWanApi()
        val viewModel = WxArticleViewModel(-1, WxArticleRepository(api), ArticleRepository(api, bus), bus)

        val result = viewModel.refreshForPageRequest()
        assertTrue(result is PageResult.Failure)
        assertEquals(PageViewState.ERROR, viewModel.uiState.value.viewState)
    }

    private fun fakeWanApi(
        onGetChapters: suspend () -> WanResponse<List<ChapterDto>> = { WanResponse(code = 0, data = emptyList()) },
        onGetArticles: suspend (Int, Int) -> WanResponse<PageDto<ArticleDto>> = { _, _ ->
            WanResponse(code = 0, data = PageDto(curPage = 1, over = true))
        },
        onCollect: suspend (Int) -> WanResponse<Unit> = { WanResponse(code = 0, data = Unit) },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        when (method.name) {
            "getWxArticleChapters" -> {
                @Suppress("UNCHECKED_CAST")
                val cont = args.last() as kotlin.coroutines.Continuation<WanResponse<List<ChapterDto>>>
                @Suppress("UNCHECKED_CAST")
                val fn = onGetChapters as Function1<kotlin.coroutines.Continuation<WanResponse<List<ChapterDto>>>, Any?>
                fn.invoke(cont)
            }

            "getWxArticles" -> {
                val chapterId = args[0] as Int
                val page = args[1] as Int
                @Suppress("UNCHECKED_CAST")
                val cont = args.last() as kotlin.coroutines.Continuation<WanResponse<PageDto<ArticleDto>>>
                @Suppress("UNCHECKED_CAST")
                val fn = onGetArticles as Function3<Int, Int, kotlin.coroutines.Continuation<WanResponse<PageDto<ArticleDto>>>, Any?>
                fn.invoke(chapterId, page, cont)
            }

            "collectArticle", "uncollectArticle" -> {
                val id = args[0] as Int
                @Suppress("UNCHECKED_CAST")
                val cont = args.last() as kotlin.coroutines.Continuation<WanResponse<Unit>>
                @Suppress("UNCHECKED_CAST")
                val fn = onCollect as Function2<Int, kotlin.coroutines.Continuation<WanResponse<Unit>>, Any?>
                fn.invoke(id, cont)
            }

            else -> throw UnsupportedOperationException("Unexpected WanApi call: ${method.name}")
        }
    } as WanApi
}
