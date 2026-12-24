package per.goweii.wanandroid.ui.viewmodel

import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.data.local.SearchHistoryStore
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.KnowledgeRepository
import per.goweii.wanandroid.data.repository.ProjectRepository
import per.goweii.wanandroid.data.repository.SearchRepository
import per.goweii.wanandroid.data.repository.WxArticleRepository
import per.goweii.wanandroid.feature.home.viewmodel.SearchResultViewModel
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleViewModel
import per.goweii.wanandroid.feature.main.viewmodel.UserArticleViewModel
import per.goweii.wanandroid.feature.project.viewmodel.ProjectArticleViewModel
import per.goweii.wanandroid.feature.question.viewmodel.QuestionViewModel
import per.goweii.wanandroid.feature.wxarticle.viewmodel.WxArticleViewModel
import per.goweii.wanandroid.ui.state.PageViewState
import java.lang.reflect.Proxy
import kotlin.coroutines.Continuation

/**
 * 第二轮 B：六个文章分页来源的页码契约（表驱动）。
 *
 * 0-based 来源：知识体系、搜索、广场；1-based 来源：项目分类、公众号、问答。
 * 服务端对 0-based 接口返回的 `curPage` 仍从 1 开始，因此“下一页 = 响应 curPage + firstPage”。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PagedArticleContractTest {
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
    fun `request pages follow server curPage for every paged article source`() = runTest(testDispatcher) {
        for (source in sources()) {
            val api = PageApi(source.firstPage)
            val vm = source.build(api, FlowEventBus())
            source.start(vm)

            assertEquals("${source.name}: first request", listOf(source.firstPage), api.pages)
            assertEquals("${source.name}: content", PageViewState.CONTENT, vm.uiState.value.viewState)

            assertEquals(
                "${source.name}: append 1",
                PageResult.Success(hasMore = true),
                vm.loadMoreForPageRequest(),
            )
            assertEquals(
                "${source.name}: append 2",
                PageResult.Success(hasMore = true),
                vm.loadMoreForPageRequest(),
            )
            assertEquals(
                "${source.name}: requested pages",
                listOf(source.firstPage, source.firstPage + 1, source.firstPage + 2),
                api.pages,
            )
            assertTrue("${source.name}: filter stays across pages", api.requests.all { it.filter == source.filter })
        }
    }

    @Test
    fun `next request is server curPage plus firstPage`() = runTest(testDispatcher) {
        for (source in sources()) {
            val api = PageApi(source.firstPage)
            api.respond = { request -> successPage(request, curPage = 10) }
            val vm = source.build(api, FlowEventBus())
            source.start(vm)

            vm.loadMoreForPageRequest()
            assertEquals(
                "${source.name}: next page after curPage=10",
                listOf(source.firstPage, 10 + source.firstPage),
                api.pages,
            )
        }
    }

    @Test
    fun `last page stops further page requests`() = runTest(testDispatcher) {
        for (source in sources()) {
            val api = PageApi(source.firstPage)
            api.respond = { request -> successPage(request, curPage = nextCurPage(source.firstPage, request.page), over = true) }
            val vm = source.build(api, FlowEventBus())
            source.start(vm)

            assertFalse("${source.name}: hasMore", vm.uiState.value.hasMore)
            assertEquals("${source.name}: no append request", PageResult.Cancelled, vm.loadMoreForPageRequest())
            assertEquals("${source.name}: request count", 1, api.pages.size)
        }
    }

    @Test
    fun `failed append keeps content and retry requests the same page`() = runTest(testDispatcher) {
        for (source in sources()) {
            val api = PageApi(source.firstPage)
            var failedOnce = false
            api.respond = { request ->
                if (!failedOnce && request.page == source.firstPage + 1) {
                    failedOnce = true
                    WanResponse(code = 500, message = "offline")
                } else {
                    successPage(request, curPage = nextCurPage(source.firstPage, request.page))
                }
            }
            val vm = source.build(api, FlowEventBus())
            source.start(vm)
            val firstItems = vm.uiState.value.items.map { it.id }

            assertTrue("${source.name}: append failure", vm.loadMoreForPageRequest() is PageResult.Failure)
            assertEquals("${source.name}: content kept", firstItems, vm.uiState.value.items.map { it.id })
            assertTrue("${source.name}: hasMore still true", vm.uiState.value.hasMore)

            assertTrue("${source.name}: retry succeeds", vm.loadMoreForPageRequest() is PageResult.Success)
            assertEquals(
                "${source.name}: retry page",
                listOf(source.firstPage, source.firstPage + 1, source.firstPage + 1),
                api.pages,
            )
        }
    }

    @Test
    fun `logout keeps loaded pages and the next page cursor`() = runTest(testDispatcher) {
        for (source in sources()) {
            val bus = FlowEventBus<AppEvent>()
            val api = PageApi(source.firstPage)
            val vm = source.build(api, bus)
            source.start(vm)
            vm.loadMoreForPageRequest()

            bus.tryPost(AppEvent.AuthStateChanged(isLoggedIn = false))
            assertEquals("${source.name}: logout does not reload", listOf(source.firstPage, source.firstPage + 1), api.pages)

            vm.loadMoreForPageRequest()
            assertEquals(
                "${source.name}: cursor survives logout",
                listOf(source.firstPage, source.firstPage + 1, source.firstPage + 2),
                api.pages,
            )
        }
    }

    @Test
    fun `refresh during append cancels the append and replaces from first page`() = runTest(testDispatcher) {
        for (source in sources()) {
            val api = PageApi(source.firstPage)
            val gate = CompletableDeferred<Unit>()
            var held = false
            api.respond = { request ->
                if (!held && request.page == source.firstPage + 1) {
                    held = true
                    gate.await()
                }
                successPage(request, curPage = nextCurPage(source.firstPage, request.page))
            }
            val vm = source.build(api, FlowEventBus())
            source.start(vm)

            val appendJob = launch { vm.loadMoreForPageRequest() }
            yield()
            assertEquals("${source.name}: append in flight", 2, api.pages.size)
            assertFalse("${source.name}: append suspended", appendJob.isCompleted)

            val refresh = vm.refreshForPageRequest()
            assertTrue("${source.name}: refresh success", refresh is PageResult.Success)
            assertEquals(
                "${source.name}: refresh requests first page",
                listOf(source.firstPage, source.firstPage + 1, source.firstPage),
                api.pages,
            )
            assertEquals(
                "${source.name}: list replaced",
                listOf(1000 + source.firstPage),
                vm.uiState.value.items.map { it.id },
            )
            appendJob.cancelAndJoin()
        }
    }

    @Test
    fun `search keyword change cancels old request and late result is ignored`() = runTest(testDispatcher) {
        val api = PageApi(0)
        val gate = CompletableDeferred<Unit>()
        api.respond = { request ->
            if (request.filter == "first") gate.await()
            successPage(request, curPage = 1, ids = if (request.filter == "first") listOf(1) else listOf(2))
        }
        val bus = FlowEventBus<AppEvent>()
        val vm = SearchResultViewModel(
            searchRepository = SearchRepository(api.api, InMemoryHistoryStore()),
            articleRepository = ArticleRepository(api.api, bus),
            eventBus = bus,
        )

        vm.search("first")
        assertEquals(listOf("first"), api.requests.map { it.filter })
        vm.search("second")
        assertEquals(listOf(2), vm.uiState.value.items.map { it.id })

        gate.complete(Unit)
        assertEquals(listOf("first", "second"), api.requests.map { it.filter })
        assertEquals(listOf(2), vm.uiState.value.items.map { it.id })
    }

    private fun nextCurPage(firstPage: Int, page: Int): Int = if (firstPage == 0) page + 1 else page

    private fun successPage(
        request: PageRequest,
        curPage: Int,
        over: Boolean = false,
        ids: List<Int> = listOf(1000 + request.page),
    ): WanResponse<PageDto<ArticleDto>> = WanResponse(
        code = 0,
        data = PageDto(
            curPage = curPage,
            over = over,
            datas = ids.map { id ->
                ArticleDto(id = id, title = "列表测试 $id", link = "https://example.com/$id")
            },
        ),
    )

    private class PageRequest(val method: String, val page: Int, val filter: String?)

    private class PageApi(private val firstPage: Int) {
        val requests = mutableListOf<PageRequest>()
        val pages: List<Int> get() = requests.map { it.page }

        var respond: suspend (PageRequest) -> WanResponse<PageDto<ArticleDto>> = { request ->
            WanResponse(
                code = 0,
                data = PageDto(
                    curPage = if (firstPage == 0) request.page + 1 else request.page,
                    over = false,
                    datas = listOf(ArticleDto(id = 1000 + request.page, title = "列表测试", link = "https://example.com")),
                ),
            )
        }

        val api: WanApi = Proxy.newProxyInstance(
            WanApi::class.java.classLoader,
            arrayOf(WanApi::class.java),
        ) { _, method, args ->
            val request = parseRequest(method.name, args)
            requests += request
            @Suppress("UNCHECKED_CAST")
            val continuation = args.last() as Continuation<WanResponse<PageDto<ArticleDto>>>
            @Suppress("UNCHECKED_CAST")
            val handler = respond as Function2<PageRequest, Continuation<WanResponse<PageDto<ArticleDto>>>, Any?>
            handler.invoke(request, continuation)
        } as WanApi

        private fun parseRequest(name: String, args: Array<Any?>): PageRequest = when (name) {
            "getProjects" -> PageRequest(name, args[0] as Int, (args[1] as Int).toString())
            "getArticlesByChapter" -> PageRequest(name, args[0] as Int, (args[1] as Int).toString())
            "searchArticles" -> PageRequest(name, args[0] as Int, args[1] as String)
            "getSquareArticles" -> PageRequest(name, args[0] as Int, null)
            "getWxArticles" -> PageRequest(name, args[1] as Int, (args[0] as Int).toString())
            "getWendaList" -> PageRequest(name, args[0] as Int, null)
            else -> throw UnsupportedOperationException("Unexpected WanApi call: $name")
        }
    }

    private class Source(
        val name: String,
        val firstPage: Int,
        val filter: String?,
        val build: (PageApi, FlowEventBus<AppEvent>) -> PagedArticleViewModel,
        val start: (PagedArticleViewModel) -> Unit = { it.loadInitialIfNeeded() },
    )

    private fun sources(): List<Source> = listOf(
        Source("project", 1, "20", { api, bus ->
            ProjectArticleViewModel(20, ProjectRepository(api.api), ArticleRepository(api.api, bus), bus)
        }),
        Source("knowledge", 0, "20", { api, bus ->
            KnowledgeArticleViewModel(20, KnowledgeRepository(api.api), ArticleRepository(api.api, bus), bus)
        }),
        Source(
            "search", 0, "kotlin",
            build = { api, bus ->
                SearchResultViewModel(
                    searchRepository = SearchRepository(api.api, InMemoryHistoryStore()),
                    articleRepository = ArticleRepository(api.api, bus),
                    eventBus = bus,
                )
            },
            start = { (it as SearchResultViewModel).search("kotlin") },
        ),
        Source("square", 0, null, { api, bus ->
            UserArticleViewModel(ArticleRepository(api.api, bus), bus)
        }),
        Source("wxarticle", 1, "20", { api, bus ->
            WxArticleViewModel(20, WxArticleRepository(api.api), ArticleRepository(api.api, bus), bus)
        }),
        Source("question", 1, null, { api, bus ->
            QuestionViewModel(ArticleRepository(api.api, bus), bus)
        }),
    )

    private class InMemoryHistoryStore : SearchHistoryStore {
        override fun getHistory(): List<String> = emptyList()
        override fun saveHistory(history: List<String>) = Unit
    }
}
