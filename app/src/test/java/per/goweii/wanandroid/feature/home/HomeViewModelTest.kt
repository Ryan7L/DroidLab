package per.goweii.wanandroid.feature.home

import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import per.goweii.wanandroid.data.local.SearchHistoryStore
import per.goweii.wanandroid.data.remote.api.DeveloperApi
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.developer.RecommendBannerDto
import per.goweii.wanandroid.data.remote.dto.developer.RecommendDto
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.BannerDto
import per.goweii.wanandroid.data.remote.dto.wan.CoinInfoDto
import per.goweii.wanandroid.data.remote.dto.wan.HotKeyDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.dto.wan.ShareArticlesDto
import per.goweii.wanandroid.data.remote.response.DevResponse
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.HomeRepository
import per.goweii.wanandroid.data.repository.SearchRepository
import per.goweii.wanandroid.data.repository.UserPageRepository
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.feature.home.viewmodel.HomeViewModel
import per.goweii.wanandroid.feature.home.viewmodel.SearchResultViewModel
import per.goweii.wanandroid.feature.home.viewmodel.SearchViewModel
import per.goweii.wanandroid.feature.home.viewmodel.UserPageViewModel
import java.io.IOException
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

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
    fun `HomeViewModel loads banners, top articles, and 0-based articles concurrently and handles pagination and setting toggles`() =
        runTest(testDispatcher) {
            var showTop = true
            var showBanner = true
            val bus = FlowEventBus<AppEvent>()
            val wanApi = fakeWanApi(
                onGetBanners = {
                    WanResponse(
                        code = 0,
                        data = listOf(BannerDto(id = 1, title = "官方Banner", imagePath = "https://img/wan.png", url = "https://wan.com", isVisible = 1)),
                    )
                },
                onGetTopArticles = {
                    WanResponse(
                        code = 0,
                        data = listOf(ArticleDto(id = 100, title = "置顶文章", collect = true)),
                    )
                },
                onGetArticles = { page ->
                    when (page) {
                        0 -> WanResponse(
                            code = 0,
                            data = PageDto(
                                curPage = 1,
                                datas = listOf(ArticleDto(id = 1, title = "首页第1页")),
                                over = false,
                            ),
                        )

                        else -> WanResponse(
                            code = 0,
                            data = PageDto(
                                curPage = 2,
                                datas = listOf(ArticleDto(id = 2, title = "首页第2页")),
                                over = true,
                            ),
                        )
                    }
                },
            )
            val devApi = fakeDeveloperApi(
                onGetRecommends = {
                    DevResponse(
                        code = 0,
                        data = RecommendDto(
                            banners = listOf(RecommendBannerDto(title = "推荐Banner", imageUrl = "https://img/dev.png", route = "wan://dev")),
                        ),
                    )
                },
            )
            val articleRepo = ArticleRepository(wanApi)
            val homeRepo = HomeRepository(wanApi = wanApi, developerApi = devApi, articleRepository = articleRepo)
            val viewModel = HomeViewModel(
                homeRepository = homeRepo,
                articleRepository = articleRepo,
                showBannerProvider = { showBanner },
                showTopProvider = { showTop },
                eventBus = bus,
            )

            viewModel.loadInitialIfNeeded()
            val initial = viewModel.uiState.value
            assertEquals(PageViewState.CONTENT, initial.viewState)
            assertEquals(listOf("推荐Banner", "官方Banner"), initial.banners.map { it.title })
            assertEquals(listOf(100, 1), initial.displayArticles.map { it.id })
            assertTrue(initial.displayArticles.first().isTop)

            // 加载下一页（0-based curPage = 1）
            val moreResult = viewModel.loadMoreForPageRequest()
            assertEquals(PageResult.Success(hasMore = false), moreResult)
            assertEquals(listOf(100, 1, 2), viewModel.uiState.value.displayArticles.map { it.id })

            // 关闭置顶与 Banner 开关
            showTop = false
            showBanner = false
            bus.tryPost(AppEvent.HomeSettingChanged(showTopChanged = true, showBannerChanged = true))
            val toggled = viewModel.uiState.value
            assertFalse(toggled.hasVisibleBanner)
            assertEquals(listOf(1, 2), toggled.displayArticles.map { it.id })

            // 退出登录清空收藏态
            bus.tryPost(AppEvent.AuthStateChanged(isLoggedIn = false))
            assertFalse(viewModel.uiState.value.topArticles.first().isCollect)
        }

    @Test
    fun `HomeViewModel transitions to ERROR when all sources fail`() = runTest(testDispatcher) {
        val wanApi = fakeWanApi(
            onGetBanners = { throw IOException("net down") },
            onGetTopArticles = { throw IOException("net down") },
            onGetArticles = { throw IOException("net down") },
        )
        val devApi = fakeDeveloperApi(onGetRecommends = { throw IOException("dev down") })
        val articleRepo = ArticleRepository(wanApi)
        val viewModel = HomeViewModel(
            homeRepository = HomeRepository(wanApi, devApi, articleRepo),
            articleRepository = articleRepo,
        )

        viewModel.loadInitialIfNeeded()

        assertEquals(PageViewState.ERROR, viewModel.uiState.value.viewState)
    }

    @Test
    fun `SearchViewModel manages hot keys and history cap while SearchResultViewModel paginates 0-based`() =
        runTest(testDispatcher) {
            val historyStore = InMemoryHistoryStore(listOf("Old1", "Old2"))
            val requestedPages = mutableListOf<Pair<Int, String>>()
            val wanApi = fakeWanApi(
                onGetHotKeys = {
                    WanResponse(
                        code = 0,
                        data = listOf(
                            HotKeyDto(id = 2, name = "Compose", order = 2, visible = 1),
                            HotKeyDto(id = 1, name = "Kotlin", order = 1, visible = 1),
                            HotKeyDto(id = 3, name = "Hidden", order = 0, visible = 0),
                        ),
                    )
                },
                onSearchArticles = { page, keyword ->
                    requestedPages += page to keyword
                    WanResponse(
                        code = 0,
                        data = PageDto(
                            curPage = page + 1,
                            datas = listOf(ArticleDto(id = 10 + page, title = "$keyword-$page")),
                            over = page >= 1,
                        ),
                    )
                },
            )
            val searchRepo = SearchRepository(wanApi = wanApi, historyStore = historyStore)
            val searchVm = SearchViewModel(searchRepository = searchRepo, maxHistoryCountProvider = { 3 })
            val resultVm = SearchResultViewModel(
                searchRepository = searchRepo,
                articleRepository = ArticleRepository(wanApi),
            )

            searchVm.loadHotKeysIfNeeded()
            assertEquals(listOf("Kotlin", "Compose"), searchVm.uiState.value.hotKeys.map { it.name })

            // 提交搜索：写入头部并按 maxCount=3 截断
            searchVm.submitSearch("Flow")
            searchVm.submitSearch("Coroutines")
            assertEquals(listOf("Coroutines", "Flow", "Old1"), searchVm.uiState.value.history)
            assertEquals(listOf("Coroutines", "Flow", "Old1"), historyStore.getHistory())
            assertTrue(searchVm.uiState.value.isShowingResult)

            // 删除单条与清空历史
            searchVm.removeHistoryItem("Flow")
            assertEquals(listOf("Coroutines", "Old1"), searchVm.uiState.value.history)
            searchVm.clearAllHistory()
            assertTrue(searchVm.uiState.value.history.isEmpty())

            // 搜索结果 0-based 分页
            resultVm.search("Coroutines")
            assertEquals(PageViewState.CONTENT, resultVm.uiState.value.viewState)
            val page2 = resultVm.loadMoreForPageRequest()
            assertEquals(PageResult.Success(hasMore = false), page2)
            assertEquals(listOf(0 to "Coroutines", 1 to "Coroutines"), requestedPages)
            assertEquals(listOf(10, 11), resultVm.uiState.value.items.map { it.id })

            resultVm.clear()
            assertTrue(resultVm.uiState.value.items.isEmpty())
        }

    @Test
    fun `UserPageViewModel loads 1-based shares and resets cleanly when switching userId`() =
        runTest(testDispatcher) {
            val calls = mutableListOf<Pair<Int, Int>>()
            val wanApi = fakeWanApi(
                onGetUserShareArticles = { userId, page ->
                    calls += userId to page
                    when (userId) {
                        10 -> WanResponse(
                            code = 0,
                            data = ShareArticlesDto(
                                coinInfo = CoinInfoDto(userId = 10, username = "Alice", coinCount = 500, rank = "12"),
                                shareArticles = PageDto(
                                    curPage = page,
                                    datas = listOf(ArticleDto(id = 100 + page, title = "Alice-$page")),
                                    over = page >= 2,
                                ),
                            ),
                        )

                        else -> WanResponse(
                            code = 0,
                            data = ShareArticlesDto(
                                coinInfo = CoinInfoDto(userId = userId, username = "EmptyUser", coinCount = 0, rank = "999"),
                                shareArticles = PageDto(curPage = 1, datas = emptyList(), over = true),
                            ),
                        )
                    }
                },
            )
            val vm = UserPageViewModel(
                userPageRepository = UserPageRepository(wanApi),
                articleRepository = ArticleRepository(wanApi),
            )

            vm.loadUser(10)
            assertEquals(PageViewState.CONTENT, vm.uiState.value.outerViewState)
            assertEquals(PageViewState.CONTENT, vm.uiState.value.listViewState)
            assertEquals("Alice", vm.uiState.value.coinInfo?.username)

            val more = vm.loadMoreForPageRequest()
            assertEquals(PageResult.Success(hasMore = false), more)
            assertEquals(listOf(10 to 1, 10 to 2), calls)
            assertEquals(listOf(101, 102), vm.uiState.value.items.map { it.id })

            // 切换到无分享文章的用户：外层展示资料 CONTENT，内层展示 EMPTY
            vm.loadUser(20)
            assertEquals(PageViewState.CONTENT, vm.uiState.value.outerViewState)
            assertEquals(PageViewState.EMPTY, vm.uiState.value.listViewState)
            assertEquals("EmptyUser", vm.uiState.value.coinInfo?.username)
        }

    private class InMemoryHistoryStore(initial: List<String> = emptyList()) : SearchHistoryStore {
        private var data = initial
        override fun getHistory(): List<String> = data
        override fun saveHistory(history: List<String>) {
            data = history
        }
    }

    @Test
    fun `cleared search ignores late responses and login without a keyword`() = runTest(testDispatcher) {
        val bus = FlowEventBus<AppEvent>()
        val pending = CompletableDeferred<Unit>()
        val keywords = mutableListOf<String>()
        val api = fakeWanApi(onSearchArticles = { _, keyword ->
            keywords += keyword
            if (keyword == "old") withContext(NonCancellable) { pending.await() }
            WanResponse(code = 0, data = PageDto(datas = listOf(ArticleDto(id = 5, title = keyword))))
        })
        val vm = SearchResultViewModel(
            SearchRepository(api, InMemoryHistoryStore(emptyList())),
            ArticleRepository(api, bus), bus,
        )
        vm.search("old")
        vm.clear()
        bus.tryPost(AppEvent.AuthStateChanged(true))
        assertTrue(vm.uiState.value.items.isEmpty())
        vm.search("new")
        pending.complete(Unit)
        assertEquals(listOf("old", "new"), keywords)
        assertEquals("new", vm.uiState.value.items.single().title)
    }

    @Test
    fun `different items can collect concurrently and fail independently`() = runTest(testDispatcher) {
        val pending = CompletableDeferred<Unit>()
        val vm = home(fakeWanApi(
            onGetArticles = {
                WanResponse(code = 0, data = PageDto(datas = listOf(ArticleDto(id = 1), ArticleDto(id = 2))))
            },
            onCollect = { id ->
                if (id == 1) {
                    pending.await()
                    WanResponse(code = 400, message = "收藏失败")
                } else {
                    WanResponse(code = 0)
                }
            },
        ))
        vm.loadInitialIfNeeded()
        vm.uiState.value.articles.forEach { vm.toggleCollect(it, true) }
        assertEquals(mapOf(1 to true), vm.uiState.value.collecting)
        pending.complete(Unit)
        assertTrue(vm.uiState.value.collecting.isEmpty())
        assertEquals(listOf(false, true), vm.uiState.value.articles.map { it.isCollect })
    }

    private fun home(
        api: WanApi,
        bus: FlowEventBus<AppEvent> = FlowEventBus(),
        showTop: () -> Boolean = { true },
    ): HomeViewModel {
        val articles = ArticleRepository(api, bus)
        return HomeViewModel(
            HomeRepository(api, fakeDeveloperApi(), articles), articles,
            showTopProvider = showTop, eventBus = bus,
        )
    }

    @Test
    fun `logout retains public pages and a failed refresh does not rewind the cursor`() = runTest(testDispatcher) {
        val pages = mutableListOf<Int>()
        val bus = FlowEventBus<AppEvent>()
        val vm = home(fakeWanApi(onGetArticles = { page ->
            pages += page
            if (pages.size == 4) throw IOException("refresh failed")
            WanResponse(code = 0, data = PageDto(
                curPage = page + 1, datas = listOf(ArticleDto(id = 10 + page, collect = page < 2)),
                over = page == 3,
            ))
        }), bus)
        vm.loadInitialIfNeeded()
        vm.loadInitialIfNeeded()
        vm.loadMoreForPageRequest()
        bus.tryPost(AppEvent.AuthStateChanged(false))
        assertTrue(vm.uiState.value.articles.none { it.isCollect })
        vm.loadMoreForPageRequest()
        assertEquals(listOf(0, 1, 2), pages)
        bus.tryPost(AppEvent.AuthStateChanged(true))
        assertEquals(PageViewState.CONTENT, vm.uiState.value.viewState)
        assertEquals(PageResult.Success(false), vm.loadMoreForPageRequest())
        bus.tryPost(AppEvent.AuthStateChanged(false))
        assertEquals(PageResult.Cancelled, vm.loadMoreForPageRequest())
        assertEquals(listOf(0, 1, 2, 0, 3), pages)
        assertEquals(listOf(10, 11, 12, 13), vm.uiState.value.articles.map { it.id })
    }

    @Test
    fun `empty auxiliary responses cannot hide list failure and retry can return empty`() = runTest(testDispatcher) {
        var fail = true
        val vm = home(fakeWanApi(onGetArticles = {
            if (fail) WanResponse(code = 500, message = "列表加载失败")
            else WanResponse(code = 0, data = PageDto(over = true))
        }))
        assertTrue(vm.refreshForPageRequest() is PageResult.Failure)
        assertEquals(PageViewState.ERROR, vm.uiState.value.viewState)
        assertEquals("列表加载失败", vm.uiState.value.initialError)
        fail = false
        vm.retry()
        assertEquals(PageViewState.EMPTY, vm.uiState.value.viewState)
        assertEquals(null, vm.uiState.value.initialError)
    }

    @Test
    fun `only visible top articles count when main list fails`() = runTest(testDispatcher) {
        var showTop = true
        val vm = home(fakeWanApi(
            onGetTopArticles = { WanResponse(code = 0, data = listOf(ArticleDto(id = 12))) },
            onGetArticles = { throw IOException("offline") },
        ), showTop = { showTop })
        assertTrue(vm.refreshForPageRequest() is PageResult.Failure)
        assertEquals(PageViewState.CONTENT, vm.uiState.value.viewState)
        showTop = false
        assertTrue(vm.refreshForPageRequest() is PageResult.Failure)
        assertEquals(PageViewState.ERROR, vm.uiState.value.viewState)
    }

    @Test
    fun `cancelled collect unlocks the item and a retry broadcasts once`() = runTest(testDispatcher) {
        val bus = FlowEventBus<AppEvent>()
        val changes = mutableListOf<AppEvent.ArticleCollectChanged>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            bus.events.filterIsInstance<AppEvent.ArticleCollectChanged>().toList(changes)
        }
        var calls = 0
        val vm = home(fakeWanApi(
            onGetArticles = { WanResponse(code = 0, data = PageDto(datas = listOf(ArticleDto(id = 7)))) },
            onCollect = {
                if (++calls == 1) throw CancellationException("request cancelled")
                WanResponse(code = 0)
            },
        ), bus)
        vm.loadInitialIfNeeded()
        val item = vm.uiState.value.articles.single()
        vm.toggleCollect(item, true)
        assertTrue(vm.uiState.value.collecting.isEmpty())
        assertTrue(changes.isEmpty())
        vm.toggleCollect(item, true)
        assertEquals(2, calls)
        assertTrue(vm.uiState.value.articles.single().isCollect)
        assertEquals(1, changes.size)
    }

    @Test
    fun `late completion cannot publish or release a new session collect for the same id`() = runTest(testDispatcher) {
        val bus = FlowEventBus<AppEvent>()
        val changes = mutableListOf<AppEvent.ArticleCollectChanged>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            bus.events.filterIsInstance<AppEvent.ArticleCollectChanged>().toList(changes)
        }
        val old = CompletableDeferred<Unit>()
        val fresh = CompletableDeferred<Unit>()
        var calls = 0
        val vm = home(fakeWanApi(
            onGetArticles = { WanResponse(code = 0, data = PageDto(datas = listOf(ArticleDto(id = 7)))) },
            onCollect = {
                val wait = if (++calls == 1) old else fresh
                withContext(NonCancellable) { wait.await() }
                WanResponse(code = 0)
            },
        ), bus)
        vm.loadInitialIfNeeded()
        val item = vm.uiState.value.articles.single()
        vm.toggleCollect(item, true)
        vm.toggleCollect(item, true)
        assertEquals(1, calls)
        bus.tryPost(AppEvent.AuthStateChanged(true))
        vm.toggleCollect(item, true)
        old.complete(Unit)
        assertEquals(mapOf(7 to true), vm.uiState.value.collecting)
        assertFalse(vm.uiState.value.articles.single().isCollect)
        assertTrue(changes.isEmpty())
        fresh.complete(Unit)
        assertEquals(1, changes.size)
        assertTrue(vm.uiState.value.collecting.isEmpty())
    }

    @Test
    fun `HomeViewModel renders regular articles before slow banner and ignores stale banner after auth switch`() =
        runTest(testDispatcher) {
            val bus = FlowEventBus<AppEvent>()
            val firstBannerGate = CompletableDeferred<WanResponse<List<BannerDto>>>()
            var bannerCalls = 0
            val wanApi = fakeWanApi(
                onGetBanners = {
                    if (++bannerCalls == 1) {
                        firstBannerGate.await()
                    } else {
                        WanResponse(
                            code = 0,
                            data = listOf(BannerDto(id = 2, title = "新会话Banner", imagePath = "https://img/2.png", url = "https://wan.com/2", isVisible = 1)),
                        )
                    }
                },
                onGetTopArticles = {
                    WanResponse(code = 0, data = listOf(ArticleDto(id = 99, title = "置顶")))
                },
                onGetArticles = {
                    WanResponse(
                        code = 0,
                        data = PageDto(curPage = 1, datas = listOf(ArticleDto(id = 1, title = "普通文章")), over = true),
                    )
                },
            )
            val vm = home(wanApi, bus)

            vm.loadInitialIfNeeded()
            // 轮播尚未返回时，普通文章和置顶必须已经可见
            assertEquals(PageViewState.CONTENT, vm.uiState.value.viewState)
            assertEquals(listOf(99, 1), vm.uiState.value.displayArticles.map { it.id })
            assertTrue(vm.uiState.value.banners.isEmpty())

            // displayArticles 在仅更新 collecting 或 banners 时应复用原列表引用
            val beforeDisplay = vm.uiState.value.displayArticles
            val collectGate = CompletableDeferred<Unit>()
            val collectVm = home(
                fakeWanApi(
                    onGetTopArticles = { WanResponse(code = 0, data = listOf(ArticleDto(id = 99, title = "置顶"))) },
                    onGetArticles = { WanResponse(code = 0, data = PageDto(curPage = 1, datas = listOf(ArticleDto(id = 1, title = "普通文章")), over = true)) },
                    onCollect = {
                        collectGate.await()
                        WanResponse(code = 0)
                    },
                ),
            )
            collectVm.loadInitialIfNeeded()
            val cachedRef = collectVm.uiState.value.displayArticles
            collectVm.toggleCollect(collectVm.uiState.value.articles.single(), true)
            assertTrue(cachedRef === collectVm.uiState.value.displayArticles)
            collectGate.complete(Unit)

            // 切号触发新刷新后，旧轮次的迟到轮播不得覆盖新会话轮播
            bus.tryPost(AppEvent.AuthStateChanged(isLoggedIn = true))
            assertEquals(listOf("新会话Banner"), vm.uiState.value.banners.map { it.title })
            firstBannerGate.complete(
                WanResponse(
                    code = 0,
                    data = listOf(BannerDto(id = 1, title = "旧轮次Banner", imagePath = "https://img/1.png", url = "https://wan.com/1", isVisible = 1)),
                ),
            )
            assertEquals(listOf("新会话Banner"), vm.uiState.value.banners.map { it.title })
            assertTrue(beforeDisplay.isNotEmpty())
        }

    private fun fakeWanApi(
        onCollect: suspend (Int) -> WanResponse<Unit> = { error("Unexpected collectArticle") },
        onGetBanners: suspend () -> WanResponse<List<BannerDto>> = { WanResponse(code = 0, data = emptyList()) },
        onGetTopArticles: suspend () -> WanResponse<List<ArticleDto>> = { WanResponse(code = 0, data = emptyList()) },
        onGetArticles: suspend (Int) -> WanResponse<PageDto<ArticleDto>> = { WanResponse(code = 0, data = PageDto(over = true)) },
        onGetHotKeys: suspend () -> WanResponse<List<HotKeyDto>> = { WanResponse(code = 0, data = emptyList()) },
        onSearchArticles: suspend (Int, String) -> WanResponse<PageDto<ArticleDto>> = { _, _ -> WanResponse(code = 0, data = PageDto(over = true)) },
        onGetUserShareArticles: suspend (Int, Int) -> WanResponse<ShareArticlesDto> = { _, _ -> WanResponse(code = 0, data = ShareArticlesDto()) },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        @Suppress("UNCHECKED_CAST")
        when (method.name) {
            "collectArticle" -> (onCollect as Function2<Int, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args.last() as kotlin.coroutines.Continuation<Any?>)

            "getBanners" -> (onGetBanners as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getTopArticles" -> (onGetTopArticles as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getArticles" -> (onGetArticles as Function2<Int, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args.last() as kotlin.coroutines.Continuation<Any?>)

            "getHotKeys" -> (onGetHotKeys as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "searchArticles" -> (onSearchArticles as Function3<Int, String, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args[1] as String, args.last() as kotlin.coroutines.Continuation<Any?>)

            "getUserShareArticles" -> (onGetUserShareArticles as Function3<Int, Int, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args[1] as Int, args.last() as kotlin.coroutines.Continuation<Any?>)

            else -> throw UnsupportedOperationException("Unexpected WanApi call: ${method.name}")
        }
    } as WanApi

    private fun fakeDeveloperApi(
        onGetRecommends: suspend () -> DevResponse<RecommendDto> = { DevResponse(code = 0, data = RecommendDto()) },
    ): DeveloperApi = Proxy.newProxyInstance(
        DeveloperApi::class.java.classLoader,
        arrayOf(DeveloperApi::class.java),
    ) { _, method, args ->
        @Suppress("UNCHECKED_CAST")
        when (method.name) {
            "getRecommends" -> (onGetRecommends as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            else -> throw UnsupportedOperationException("Unexpected DeveloperApi call: ${method.name}")
        }
    } as DeveloperApi
}
