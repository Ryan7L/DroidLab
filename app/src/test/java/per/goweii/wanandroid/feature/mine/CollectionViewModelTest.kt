package per.goweii.wanandroid.feature.mine

import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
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
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.CoinInfoDto
import per.goweii.wanandroid.data.remote.dto.wan.CollectArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.FriendLinkDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.dto.wan.ShareArticlesDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.CollectionRepository
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionArticleViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionLinkViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.MyShareViewModel
import per.goweii.wanandroid.testing.StubWanApi
import per.goweii.wanandroid.testing.createSignedInTestAuthManager
import per.goweii.wanandroid.data.remote.dto.wan.AuthDto
import per.goweii.wanandroid.ui.state.PageViewState

@OptIn(ExperimentalCoroutinesApi::class)
class CollectionViewModelTest {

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
    fun `CollectionArticleViewModel paginates 0-based and uncollects by collectId and originId`() =
        runTest(testDispatcher) {
            val pages = mutableListOf<Int>()
            val uncollectCalls = mutableListOf<Pair<Int, Int>>()
            val bus = FlowEventBus<AppEvent>()
            val api = fakeWanApi(
                onGetCollectList = { page ->
                    pages += page
                    when (page) {
                        0 -> WanResponse(
                            code = 0,
                            data = PageDto(
                                curPage = 1,
                                datas = listOf(
                                    CollectArticleDto(id = 501, originId = 1001, title = "站内收藏", link = "/blog/show/1"),
                                    CollectArticleDto(id = 502, originId = -1, title = "站外收藏", link = "https://kotlinlang.org"),
                                ),
                                over = false,
                            ),
                        )

                        else -> WanResponse(
                            code = 0,
                            data = PageDto(
                                curPage = 2,
                                datas = listOf(
                                    CollectArticleDto(id = 503, originId = 1003, title = "第二页收藏", link = "https://android.com"),
                                ),
                                over = true,
                            ),
                        )
                    }
                },
                onUncollectFromMine = { id, originId ->
                    uncollectCalls += id to originId
                    WanResponse(code = 0, data = Unit)
                },
            )
            val repo = CollectionRepository(createAuthManager(api, bus), api, bus)
            val vm = CollectionArticleViewModel(repo, bus)

            val events = mutableListOf<AppEvent>()
            val collector = launch { bus.events.collect { events += it } }

            vm.loadInitialIfNeeded()
            assertEquals(PageViewState.CONTENT, vm.uiState.value.viewState)
            assertEquals("https://www.wanandroid.com/blog/show/1", vm.uiState.value.items.first().article.url)

            assertEquals(PageResult.Success(hasMore = false), vm.loadMoreForPageRequest())
            assertEquals(listOf(0, 1), pages)
            assertEquals(listOf(501, 502, 503), vm.uiState.value.items.map { it.collectId })

            // 取消收藏站内文章：透传 collectId=501 + originId=1001 并广播事件
            vm.uncollect(vm.uiState.value.items.first())
            assertEquals(listOf(501 to 1001), uncollectCalls)
            assertEquals(listOf(502, 503), vm.uiState.value.items.map { it.collectId })
            val emitted = events.filterIsInstance<AppEvent.ArticleCollectChanged>().single()
            assertEquals(1001L, emitted.articleId)
            assertEquals(1001L, emitted.originId)
            collector.cancel()
        }

    @Test
    fun `article collect event never matches an unrelated collectId`() = runTest(testDispatcher) {
        val bus = FlowEventBus<AppEvent>()
        val api = fakeWanApi(
            onGetCollectList = { page ->
                WanResponse(
                    code = 0,
                    data = PageDto(
                        curPage = 1,
                        datas = listOf(
                            CollectArticleDto(id = 100, originId = 1000, title = "A", link = "/blog/show/1000"),
                            CollectArticleDto(id = 101, originId = 2000, title = "B", link = "/blog/show/2000"),
                            CollectArticleDto(id = 502, originId = -1, title = "site", link = "https://kotlinlang.org"),
                        ),
                        over = true,
                    ),
                )
            },
        )
        val repo = CollectionRepository(createAuthManager(api, bus), api, bus)
        val vm = CollectionArticleViewModel(repo, bus)
        vm.loadInitialIfNeeded()
        assertEquals(listOf(100, 101, 502), vm.uiState.value.items.map { it.collectId })

        // 通用文章取消收藏事件只带 articleId=101，不能把 collectId 恰好为 101 的其它条目误删。
        bus.tryPost(AppEvent.ArticleCollectChanged(articleId = 101, collected = false))
        assertEquals(listOf(100, 101, 502), vm.uiState.value.items.map { it.collectId })

        // 原文章 ID 仍按 originId 命中并移除 A。
        bus.tryPost(AppEvent.ArticleCollectChanged(articleId = 1000, collected = false))
        assertEquals(listOf(101, 502), vm.uiState.value.items.map { it.collectId })

        // “我的收藏”取消站外收藏（originId<0）时携带 collectId 仍能移除对应记录。
        bus.tryPost(AppEvent.ArticleCollectChanged(articleId = 502, collected = false, collectId = 502))
        assertEquals(listOf(101), vm.uiState.value.items.map { it.collectId })
    }

    @Test
    fun `MyShareViewModel clears old account data when logged out and starts in LOADING`() =
        runTest(testDispatcher) {
            val bus = FlowEventBus<AppEvent>()
            val api = fakeWanApi(
                onGetMySharedArticles = { page ->
                    WanResponse(
                        code = 0,
                        data = ShareArticlesDto(
                            shareArticles = PageDto(
                                curPage = page,
                                datas = listOf(ArticleDto(id = 700 + page, title = "Share-$page")),
                                over = true,
                            ),
                        ),
                    )
                },
            )
            val repo = CollectionRepository(createAuthManager(api, bus), api, bus)
            val vm = MyShareViewModel(repo, ArticleRepository(api, bus), bus)
            assertEquals(PageViewState.LOADING, vm.uiState.value.viewState)

            vm.loadInitialIfNeeded()
            assertTrue(vm.uiState.value.items.isNotEmpty())

            bus.tryPost(AppEvent.AuthStateChanged(isLoggedIn = false))
            assertTrue(vm.uiState.value.items.isEmpty())
            assertEquals(0, vm.uiState.value.totalCount)
            assertEquals(PageViewState.EMPTY, vm.uiState.value.viewState)
        }

    @Test
    fun `both collection tabs clear on expiry and reload from page zero on login`() = runTest(testDispatcher) {
        val bus = FlowEventBus<AppEvent>()
        var user = 7
        val pages = mutableListOf<Int>()
        val api = object : StubWanApi() {
            override suspend fun login(username: String, password: String) =
                WanResponse(code = 0, data = AuthDto(id = user, username = username))
            override suspend fun getCollectList(page: Int, pageSize: Int?): WanResponse<PageDto<CollectArticleDto>> {
                pages += page
                return WanResponse(code = 0, data = PageDto(curPage = 1, datas = listOf(CollectArticleDto(id = user))))
            }
            override suspend fun getCollectWebsites() =
                WanResponse(code = 0, data = listOf(FriendLinkDto(id = user)))
        }
        val auth = createSignedInTestAuthManager(api, bus)
        val repo = CollectionRepository(auth, api, bus)
        val articles = CollectionArticleViewModel(repo, bus)
        val links = CollectionLinkViewModel(repo, bus)
        articles.loadInitialIfNeeded()
        links.loadInitialIfNeeded()
        assertEquals(7, articles.uiState.value.items.single().collectId)
        assertEquals(7, links.uiState.value.items.single().id)
        auth.handleAuthExpired()
        assertEquals(PageViewState.EMPTY, articles.uiState.value.viewState)
        assertEquals(PageViewState.EMPTY, links.uiState.value.viewState)
        user = 9
        auth.login("bob", "123456")
        assertEquals(listOf(0, 0), pages)
        assertEquals(9, articles.uiState.value.items.single().collectId)
        assertEquals(9, links.uiState.value.items.single().id)
    }

    @Test
    fun `CollectionLinkViewModel reverses list, edits, deletes, and syncs external uncollect`() =
        runTest(testDispatcher) {
            val bus = FlowEventBus<AppEvent>()
            val api = fakeWanApi(
                onGetCollectWebsites = {
                    WanResponse(
                        code = 0,
                        data = listOf(
                            FriendLinkDto(id = 1, name = "Old", link = "https://old.com"),
                            FriendLinkDto(id = 2, name = "New", link = "https://new.com"),
                        ),
                    )
                },
                onUpdateCollectWebsite = { id, name, link ->
                    WanResponse(code = 0, data = FriendLinkDto(id = id, name = name, link = link))
                },
                onDeleteCollectWebsite = { WanResponse(code = 0, data = Unit) },
            )
            val repo = CollectionRepository(createAuthManager(api, bus), api, bus)
            val vm = CollectionLinkViewModel(repo, bus)

            vm.loadInitialIfNeeded()
            assertEquals(listOf(2, 1), vm.uiState.value.items.map { it.id })

            vm.updateWebsite(id = 1, name = "Updated", link = "https://updated.com")
            assertEquals("Updated", vm.uiState.value.items.first { it.id == 1 }.name)

            vm.deleteWebsite(id = 2)
            assertEquals(listOf(1), vm.uiState.value.items.map { it.id })

            bus.tryPost(AppEvent.WebsiteCollectChanged(collectId = 1, collected = false))
            assertTrue(vm.uiState.value.items.isEmpty())
            assertEquals(PageViewState.EMPTY, vm.uiState.value.viewState)
        }

    @Test
    fun `MyShareViewModel paginates 1-based, deletes share, and refreshes on ArticleShared`() =
        runTest(testDispatcher) {
            val bus = FlowEventBus<AppEvent>()
            var fetchCount = 0
            val api = fakeWanApi(
                onGetMySharedArticles = { page ->
                    fetchCount++
                    WanResponse(
                        code = 0,
                        data = ShareArticlesDto(
                            coinInfo = CoinInfoDto(userId = 7, username = "alice"),
                            shareArticles = PageDto(
                                curPage = page,
                                datas = listOf(ArticleDto(id = 700 + page, title = "Share-$page")),
                                over = page >= 2,
                            ),
                        ),
                    )
                },
                onDeleteMySharedArticle = { WanResponse(code = 0, data = Unit) },
            )
            val repo = CollectionRepository(createAuthManager(api, bus), api, bus)
            val vm = MyShareViewModel(repo, ArticleRepository(api, bus), bus)

            vm.loadInitialIfNeeded()
            assertEquals(listOf(701), vm.uiState.value.items.map { it.id })
            assertEquals(PageResult.Success(hasMore = false), vm.loadMoreForPageRequest())
            assertEquals(listOf(701, 702), vm.uiState.value.items.map { it.id })

            vm.deleteShare(vm.uiState.value.items.first())
            assertEquals(listOf(702), vm.uiState.value.items.map { it.id })

            val beforeShare = fetchCount
            bus.tryPost(AppEvent.ArticleShared)
            assertEquals(beforeShare + 1, fetchCount)
        }

    @Test
    fun `MyShareViewModel counts only loaded audit states and decrements total once on delete`() =
        runTest(testDispatcher) {
            val bus = FlowEventBus<AppEvent>()
            val allItems = (1..40).map { i ->
                ArticleDto(
                    id = i,
                    title = "Share-$i",
                    audit = if (i <= 38) 1 else 0,
                )
            }
            val api = fakeWanApi(
                onGetMySharedArticles = { page ->
                    val slice = if (page == 1) allItems.subList(0, 20) else allItems.subList(20, 40)
                    WanResponse(
                        code = 0,
                        data = ShareArticlesDto(
                            coinInfo = CoinInfoDto(userId = 7, username = "alice"),
                            shareArticles = PageDto(
                                curPage = page,
                                datas = slice,
                                over = page >= 2,
                                total = 40,
                            ),
                        ),
                    )
                },
                onDeleteMySharedArticle = { WanResponse(code = 0, data = Unit) },
            )
            val repo = CollectionRepository(createAuthManager(api, bus), api, bus)
            val vm = MyShareViewModel(repo, ArticleRepository(api, bus), bus)

            vm.loadInitialIfNeeded()
            val page1 = vm.uiState.value
            assertEquals(40, page1.displayTotalCount)
            assertEquals(20, page1.passedCount)
            assertEquals(0, page1.pendingCount)
            assertTrue(page1.isPartialStats)

            vm.setFilter(per.goweii.wanandroid.feature.mine.viewmodel.ShareAuditFilter.PENDING)
            assertTrue(vm.uiState.value.isFilteredEmptyWithMore)

            // Deleting while total > loaded must decrement totalCount exactly once even with event + callback
            vm.deleteShare(page1.items.first())
            assertEquals(39, vm.uiState.value.totalCount)
            assertEquals(19, vm.uiState.value.passedCount)

            // Loading page 2 populates the 2 pending items and completes counts
            assertEquals(PageResult.Success(hasMore = false), vm.loadMoreForPageRequest())
            val full = vm.uiState.value
            assertEquals(37, full.passedCount)
            assertEquals(2, full.pendingCount)
            assertEquals(2, full.filteredItems.size)
            assertFalse(full.isPartialStats)
        }

    private fun createAuthManager(
        api: WanApi,
        eventBus: FlowEventBus<AppEvent>,
    ): AuthManager = createSignedInTestAuthManager(api, eventBus)

    private fun fakeWanApi(
        onGetCollectList: suspend (Int) -> WanResponse<PageDto<CollectArticleDto>> = { WanResponse(code = 0, data = PageDto(over = true)) },
        onUncollectFromMine: suspend (Int, Int) -> WanResponse<Unit> = { _, _ -> WanResponse(code = 0, data = Unit) },
        onGetCollectWebsites: suspend () -> WanResponse<List<FriendLinkDto>> = { WanResponse(code = 0, data = emptyList()) },
        onUpdateCollectWebsite: suspend (Int, String, String) -> WanResponse<FriendLinkDto> = { id, name, link ->
            WanResponse(code = 0, data = FriendLinkDto(id = id, name = name, link = link))
        },
        onDeleteCollectWebsite: suspend (Int) -> WanResponse<Unit> = { WanResponse(code = 0, data = Unit) },
        onGetMySharedArticles: suspend (Int) -> WanResponse<ShareArticlesDto> = { WanResponse(code = 0, data = ShareArticlesDto()) },
        onDeleteMySharedArticle: suspend (Int) -> WanResponse<Unit> = { WanResponse(code = 0, data = Unit) },
    ): WanApi = object : StubWanApi() {
        override suspend fun getCollectList(page: Int, pageSize: Int?): WanResponse<PageDto<CollectArticleDto>> =
            onGetCollectList(page)

        override suspend fun uncollectFromMine(id: Int, originId: Int): WanResponse<Unit> =
            onUncollectFromMine(id, originId)

        override suspend fun getCollectWebsites(): WanResponse<List<FriendLinkDto>> =
            onGetCollectWebsites()

        override suspend fun updateCollectWebsite(id: Int, name: String, link: String): WanResponse<FriendLinkDto> =
            onUpdateCollectWebsite(id, name, link)

        override suspend fun deleteCollectWebsite(id: Int): WanResponse<Unit> =
            onDeleteCollectWebsite(id)

        override suspend fun getMySharedArticles(page: Int, pageSize: Int?): WanResponse<ShareArticlesDto> =
            onGetMySharedArticles(page)

        override suspend fun deleteMySharedArticle(articleId: Int): WanResponse<Unit> =
            onDeleteMySharedArticle(articleId)
    }
}
