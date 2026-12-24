package per.goweii.wanandroid.feature.project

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
import per.goweii.wanandroid.data.repository.ProjectRepository
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.ui.viewmodel.ArticlePageUiEvent
import per.goweii.wanandroid.feature.project.viewmodel.ProjectArticleViewModel
import per.goweii.wanandroid.feature.project.viewmodel.ProjectUiEvent
import per.goweii.wanandroid.feature.project.viewmodel.ProjectViewModel
import java.io.IOException
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectViewModelTest {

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
    fun `project view model loads tree once and emits error on failure`() = runTest {
        var fail = true
        var calls = 0
        val api = fakeWanApi(
            onGetTree = {
                calls++
                if (fail) throw IOException("network error")
                WanResponse(
                    code = 0,
                    data = listOf(
                        ChapterDto(id = 294, name = "完整项目"),
                        ChapterDto(id = 402, name = "跨平台应用"),
                    ),
                )
            },
        )
        val viewModel = ProjectViewModel(ProjectRepository(api))

        viewModel.loadInitialIfNeeded()
        assertFalse(viewModel.uiState.value.hasLoadedOnce)
        assertTrue(viewModel.uiEvents.first() is ProjectUiEvent.Error)

        fail = false
        viewModel.loadInitialIfNeeded()
        viewModel.loadInitialIfNeeded()

        assertEquals(2, calls)
        assertEquals(listOf(294, 402), viewModel.uiState.value.chapters.map { it.id })
        assertTrue(viewModel.uiState.value.hasLoadedOnce)
    }

    @Test
    fun `project article view model paginates 1-based without skipping pages and syncs collect`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val requestedPages = mutableListOf<Int>()
        val api = fakeWanApi(
            onGetProjects = { page, cid ->
                assertEquals(294, cid)
                requestedPages += page
                when (page) {
                    1 -> WanResponse(
                        code = 0,
                        data = PageDto(
                            curPage = 1,
                            datas = listOf(
                                ArticleDto(id = 501, title = "项目 A", link = "https://example.com/p1", collect = false),
                            ),
                            over = false,
                        ),
                    )

                    else -> WanResponse(
                        code = 0,
                        data = PageDto(
                            curPage = 2,
                            datas = listOf(
                                ArticleDto(id = 502, title = "项目 B", link = "https://example.com/p2", collect = false),
                            ),
                            over = true,
                        ),
                    )
                }
            },
            onCollect = { throw IOException("failed") },
        )
        val viewModel = ProjectArticleViewModel(
            chapterId = 294,
            projectRepository = ProjectRepository(api),
            articleRepository = ArticleRepository(wanApi = api, eventBus = bus),
            eventBus = bus,
        )

        assertEquals(PageResult.Success(hasMore = true), viewModel.refreshForPageRequest())
        bus.tryPost(AppEvent.AuthStateChanged(isLoggedIn = false))
        assertEquals(PageResult.Success(hasMore = false), viewModel.loadMoreForPageRequest())
        assertEquals(PageResult.Cancelled, viewModel.loadMoreForPageRequest())
        assertEquals(listOf(1, 2), requestedPages)
        assertEquals(listOf(501, 502), viewModel.uiState.value.items.map { it.id })

        // 外部收藏事件同步到列表
        bus.tryPost(AppEvent.ArticleCollectChanged(articleId = 501L, collected = true))
        assertTrue(viewModel.uiState.value.items[0].isCollect)

        // 取消收藏失败时发出带 articleId 的错误事件以还原按钮状态
        viewModel.toggleCollect(viewModel.uiState.value.items[0], targetCollect = false)
        val errorEvent = viewModel.uiEvents.first() as ArticlePageUiEvent.Error
        assertEquals(501, errorEvent.articleId)
        assertTrue(viewModel.uiState.value.items[0].isCollect)
    }

    @Test
    fun `invalid chapterId enters ERROR immediately`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val api = fakeWanApi()
        val viewModel = ProjectArticleViewModel(
            chapterId = 0,
            projectRepository = ProjectRepository(api),
            articleRepository = ArticleRepository(wanApi = api, eventBus = bus),
            eventBus = bus,
        )

        val result = viewModel.refreshForPageRequest()
        assertTrue(result is PageResult.Failure)
        assertEquals(PageViewState.ERROR, viewModel.uiState.value.viewState)
    }

    private fun fakeWanApi(
        onGetTree: suspend () -> WanResponse<List<ChapterDto>> = { WanResponse(code = 0, data = emptyList()) },
        onGetProjects: suspend (Int, Int) -> WanResponse<PageDto<ArticleDto>> = { _, _ ->
            WanResponse(code = 0, data = PageDto(curPage = 1, over = true))
        },
        onCollect: suspend (Int) -> WanResponse<Unit> = { WanResponse(code = 0, data = Unit) },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        when (method.name) {
            "getProjectTree" -> {
                @Suppress("UNCHECKED_CAST")
                val cont = args.last() as kotlin.coroutines.Continuation<WanResponse<List<ChapterDto>>>
                @Suppress("UNCHECKED_CAST")
                val fn = onGetTree as Function1<kotlin.coroutines.Continuation<WanResponse<List<ChapterDto>>>, Any?>
                fn.invoke(cont)
            }

            "getProjects" -> {
                val page = args[0] as Int
                val cid = args[1] as Int
                @Suppress("UNCHECKED_CAST")
                val cont = args.last() as kotlin.coroutines.Continuation<WanResponse<PageDto<ArticleDto>>>
                @Suppress("UNCHECKED_CAST")
                val fn = onGetProjects as Function3<Int, Int, kotlin.coroutines.Continuation<WanResponse<PageDto<ArticleDto>>>, Any?>
                fn.invoke(page, cid, cont)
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
