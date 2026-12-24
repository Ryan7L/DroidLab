package per.goweii.wanandroid.feature.knowledge

import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import per.goweii.wanandroid.data.repository.KnowledgeRepository
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleHostViewModel
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleViewModel
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeTabItem
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeViewModel
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class KnowledgeViewModelTest {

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
    fun `knowledge view model loads system tree once`() = runTest {
        var calls = 0
        val api = fakeWanApi(
            onGetTree = {
                calls++
                WanResponse(code = 0, data = sampleTree())
            },
        )
        val viewModel = KnowledgeViewModel(KnowledgeRepository(api))

        viewModel.loadInitialIfNeeded()
        viewModel.loadInitialIfNeeded()

        assertEquals(1, calls)
        assertEquals(PageViewState.CONTENT, viewModel.uiState.value.viewState)
        assertEquals(2, viewModel.uiState.value.items.size)
        assertEquals(2, viewModel.uiState.value.items.first().children.size)
    }

    @Test
    fun `host view model resolves chapter by child id when superChapterId is absent`() = runTest {
        val api = fakeWanApi(onGetTree = { WanResponse(code = 0, data = sampleTree()) })
        val hostVm = KnowledgeArticleHostViewModel(KnowledgeRepository(api))

        hostVm.initByIds(superChapterId = 0, superChapterName = "", chapterId = 61)

        val state = hostVm.uiState.value
        assertEquals(PageViewState.CONTENT, state.viewState)
        assertEquals("开发环境", state.title)
        assertEquals(1, state.initialPosition)
        assertEquals(listOf(60, 61), state.tabs.map { it.id })
    }

    @Test
    fun `host view model direct init enters CONTENT without network`() = runTest {
        val api = fakeWanApi(onGetTree = { error("should not hit network") })
        val hostVm = KnowledgeArticleHostViewModel(KnowledgeRepository(api))

        hostVm.initDirect(
            title = "常用控件",
            tabs = listOf(KnowledgeTabItem(70, "ListView"), KnowledgeTabItem(71, "RecyclerView")),
            initialPosition = 1,
        )

        val state = hostVm.uiState.value
        assertEquals(PageViewState.CONTENT, state.viewState)
        assertEquals("常用控件", state.title)
        assertEquals(1, state.initialPosition)
        assertEquals(2, state.tabs.size)
    }

    @Test
    fun `knowledge article view model paginates 0-based correctly`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val requestedPages = mutableListOf<Int>()
        val api = fakeWanApi(
            onGetArticles = { page, cid ->
                assertEquals(60, cid)
                requestedPages += page
                when (page) {
                    0 -> WanResponse(
                        code = 0,
                        data = PageDto(
                            curPage = 1,
                            datas = listOf(
                                ArticleDto(id = 1001, title = "Android Studio 技巧", link = "https://example.com/1"),
                            ),
                            over = false,
                        ),
                    )

                    else -> WanResponse(
                        code = 0,
                        data = PageDto(
                            curPage = 2,
                            datas = listOf(
                                ArticleDto(id = 1002, title = "Gradle 构建优化", link = "https://example.com/2"),
                            ),
                            over = true,
                        ),
                    )
                }
            },
        )
        val viewModel = KnowledgeArticleViewModel(
            chapterId = 60,
            knowledgeRepository = KnowledgeRepository(api),
            articleRepository = ArticleRepository(wanApi = api, eventBus = bus),
            eventBus = bus,
        )

        assertEquals(PageResult.Success(hasMore = true), viewModel.refreshForPageRequest())
        bus.tryPost(AppEvent.AuthStateChanged(isLoggedIn = false))
        assertEquals(PageResult.Success(hasMore = false), viewModel.loadMoreForPageRequest())
        assertEquals(PageResult.Cancelled, viewModel.loadMoreForPageRequest())
        assertEquals(listOf(0, 1), requestedPages)
        assertEquals(listOf(1001, 1002), viewModel.uiState.value.items.map { it.id })
        assertFalse(viewModel.uiState.value.hasMore)
        assertTrue(viewModel.uiState.value.viewState == PageViewState.CONTENT)
    }

    private fun sampleTree(): List<ChapterDto> = listOf(
        ChapterDto(
            id = 150,
            name = "开发环境",
            children = listOf(
                ChapterDto(id = 60, name = "Android Studio相关"),
                ChapterDto(id = 61, name = "gradle"),
            ),
        ),
        ChapterDto(
            id = 160,
            name = "四大组件",
            children = listOf(
                ChapterDto(id = 70, name = "Activity"),
            ),
        ),
    )

    private fun fakeWanApi(
        onGetTree: suspend () -> WanResponse<List<ChapterDto>> = { WanResponse(code = 0, data = emptyList()) },
        onGetArticles: suspend (Int, Int) -> WanResponse<PageDto<ArticleDto>> = { _, _ ->
            WanResponse(code = 0, data = PageDto(curPage = 1, over = true))
        },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        when (method.name) {
            "getSystemTree" -> {
                @Suppress("UNCHECKED_CAST")
                val cont = args.last() as kotlin.coroutines.Continuation<WanResponse<List<ChapterDto>>>
                @Suppress("UNCHECKED_CAST")
                val fn = onGetTree as Function1<kotlin.coroutines.Continuation<WanResponse<List<ChapterDto>>>, Any?>
                fn.invoke(cont)
            }

            "getArticlesByChapter" -> {
                val page = args[0] as Int
                val cid = args[1] as Int
                @Suppress("UNCHECKED_CAST")
                val cont = args.last() as kotlin.coroutines.Continuation<WanResponse<PageDto<ArticleDto>>>
                @Suppress("UNCHECKED_CAST")
                val fn = onGetArticles as Function3<Int, Int, kotlin.coroutines.Continuation<WanResponse<PageDto<ArticleDto>>>, Any?>
                fn.invoke(page, cid, cont)
            }

            else -> throw UnsupportedOperationException("Unexpected WanApi call: ${method.name}")
        }
    } as WanApi
}
