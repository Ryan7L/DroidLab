package per.goweii.wanandroid.feature.main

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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.core.auth.AuthSession
import per.goweii.wanandroid.core.auth.AuthSessionStore
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.data.local.model.ReadLaterModel
import per.goweii.wanandroid.data.remote.api.DeveloperApi
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.developer.AdvertDto
import per.goweii.wanandroid.data.remote.dto.developer.AppVersionDto
import per.goweii.wanandroid.data.remote.dto.developer.BetaUserDto
import per.goweii.wanandroid.data.remote.dto.developer.GrayConfigDto
import per.goweii.wanandroid.data.remote.dto.developer.HomePageDto
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.AuthDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.response.DevResponse
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.DeveloperConfigRepository
import per.goweii.wanandroid.data.repository.ReadLaterRepository
import per.goweii.wanandroid.feature.main.viewmodel.MainStartupEvent
import per.goweii.wanandroid.feature.main.viewmodel.MainViewModel
import per.goweii.wanandroid.feature.main.viewmodel.ShareArticleUiEvent
import per.goweii.wanandroid.feature.main.viewmodel.ShareArticleViewModel
import per.goweii.wanandroid.feature.main.viewmodel.SquareViewModel
import per.goweii.wanandroid.testing.InMemoryReadLaterDao
import per.goweii.wanandroid.testing.InMemorySessionStore
import per.goweii.wanandroid.testing.StubWanApi
import per.goweii.wanandroid.testing.createTestAuthManager
import per.goweii.wanandroid.testing.unstubbedApi

@OptIn(ExperimentalCoroutinesApi::class)
class MainBatchAViewModelTest {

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
    fun `SquareViewModel paginates 0-based and reacts to ArticleShared and ArticleDeleted`() =
        runTest(testDispatcher) {
            val pages = mutableListOf<Int>()
            val bus = FlowEventBus<AppEvent>()
            val api = fakeWanApi(
                onGetSquareArticles = { page ->
                    pages += page
                    when (page) {
                        0 -> WanResponse(
                            code = 0,
                            data = PageDto(
                                curPage = 1,
                                datas = listOf(
                                    ArticleDto(id = 101, title = "广场第一篇", link = "https://example.com/101"),
                                    ArticleDto(id = 102, title = "广场第二篇", link = "https://example.com/102"),
                                ),
                                over = false,
                            ),
                        )

                        else -> WanResponse(
                            code = 0,
                            data = PageDto(
                                curPage = 2,
                                datas = listOf(
                                    ArticleDto(id = 103, title = "广场第三篇", link = "https://example.com/103"),
                                ),
                                over = true,
                            ),
                        )
                    }
                },
            )
            val repo = ArticleRepository(wanApi = api, eventBus = bus)
            val vm = SquareViewModel(articleRepository = repo, eventBus = bus)

            vm.loadInitialIfNeeded()
            assertEquals(listOf(0), pages)
            assertEquals(listOf(101, 102), vm.uiState.value.items.map { it.id })

            assertEquals(PageResult.Success(hasMore = false), vm.loadMoreForPageRequest())
            assertEquals(listOf(0, 1), pages)
            assertEquals(listOf(101, 102, 103), vm.uiState.value.items.map { it.id })

            // 收到删除事件应即时移除对应文章
            bus.tryPost(AppEvent.ArticleDeleted(102))
            assertEquals(listOf(101, 103), vm.uiState.value.items.map { it.id })

            // 收到发布分享事件应重新刷新第 0 页
            bus.tryPost(AppEvent.ArticleShared)
            assertEquals(listOf(0, 1, 0), pages)
        }

    @Test
    fun `ShareArticleViewModel submits article and broadcasts ArticleShared`() = runTest(testDispatcher) {
        val bus = FlowEventBus<AppEvent>()
        val submitted = mutableListOf<Pair<String, String>>()
        val api = fakeWanApi(
            onShareArticle = { title, link ->
                submitted += title to link
                WanResponse(code = 0, data = Unit)
            },
        )
        val repo = ArticleRepository(wanApi = api, eventBus = bus)
        val vm = ShareArticleViewModel(repo)

        val busEvents = mutableListOf<AppEvent>()
        val uiEvents = mutableListOf<ShareArticleUiEvent>()
        val busJob = launch { bus.events.collect { busEvents += it } }
        val uiJob = launch { vm.uiEvents.collect { uiEvents += it } }

        vm.shareArticle("Kotlin 2.3 新特性", "https://kotlinlang.org")

        assertEquals(listOf("Kotlin 2.3 新特性" to "https://kotlinlang.org"), submitted)
        assertEquals(listOf(ShareArticleUiEvent.ShareSuccess), uiEvents)
        assertTrue(busEvents.any { it is AppEvent.ArticleShared })

        busJob.cancel()
        uiJob.cancel()
    }

    @Test
    fun `MainViewModel loads startup config advert update readLater and checks beta whitelist`() =
        runTest(testDispatcher) {
            val bus = FlowEventBus<AppEvent>()
            val dao = FakeReadLaterDao().apply {
                insert(ReadLaterModel("https://wanandroid.com/read", "继续阅读", 100L))
            }
            val readLaterRepo = ReadLaterRepository { dao }
            val stableDto = AppVersionDto(versionCode = 92, versionName = "2.3.6")
            val betaDto = AppVersionDto(versionCode = 93, versionName = "2.3.7-beta1")
            val advertDto = AdvertDto(displayMode = 1, imageUrl = "https://img/ad.png")
            val homeDto = HomePageDto(homeTitle = "节日首页", toolbarBgColor = "#FF0000")
            val grayDto = GrayConfigDto(enable = false)

            val devApi = fakeDeveloperApi(
                onGetHomePageConfig = { DevResponse(code = 0, data = homeDto) },
                onGetGrayConfig = { DevResponse(code = 0, data = grayDto) },
                onGetAdvert = { DevResponse(code = 0, data = advertDto) },
                onGetAppVersion = { DevResponse(code = 0, data = stableDto) },
                onGetBetaUsers = { DevResponse(code = 0, data = listOf(BetaUserDto(userId = 42L, username = "beta"))) },
                onGetBetaAppVersion = { DevResponse(code = 0, data = betaDto) },
            )
            val authManager = createAuthManager(
                wanApi = fakeWanApi(),
                sessionStore = InMemorySessionStore(AuthSession(user = AuthDto(id = 42, username = "beta"))),
                eventBus = bus,
            )
            val vm = MainViewModel(
                developerConfigRepository = DeveloperConfigRepository(devApi),
                readLaterRepository = readLaterRepo,
                authManager = authManager,
                eventBus = bus,
                readLaterDelayMs = 0L,
            )

            val startupEvents = mutableListOf<MainStartupEvent>()
            val busEvents = mutableListOf<AppEvent>()
            val startupJob = launch { vm.startupEvents.collect { startupEvents += it } }
            val busJob = launch { bus.events.collect { busEvents += it } }

            vm.loadStartupTasks()
            vm.checkBetaUpdate()

            assertTrue(startupEvents.any { it is MainStartupEvent.ConfigLoaded && it.homePage == homeDto })
            assertTrue(startupEvents.any { it is MainStartupEvent.AdvertLoaded && it.advert == advertDto })
            assertTrue(startupEvents.any { it is MainStartupEvent.StableUpdateLoaded && it.version == stableDto })
            assertTrue(startupEvents.any { it is MainStartupEvent.BetaUpdateLoaded && it.version == betaDto })
            assertTrue(startupEvents.any { it is MainStartupEvent.ReadLaterLoaded && it.article?.title == "继续阅读" })
            assertTrue(busEvents.any { it is AppEvent.HomeActionBarConfig && it.homeTitle == "节日首页" })

            startupJob.cancel()
            busJob.cancel()
        }

    @Test
    fun `MainViewModel skips beta update when user not in whitelist`() = runTest(testDispatcher) {
        val bus = FlowEventBus<AppEvent>()
        val devApi = fakeDeveloperApi(
            onGetBetaUsers = { DevResponse(code = 0, data = listOf(BetaUserDto(userId = 999L, username = "other"))) },
        )
        val authManager = createAuthManager(
            wanApi = fakeWanApi(),
            sessionStore = InMemorySessionStore(AuthSession(user = AuthDto(id = 42, username = "normal"))),
            eventBus = bus,
        )
        val vm = MainViewModel(
            developerConfigRepository = DeveloperConfigRepository(devApi),
            readLaterRepository = ReadLaterRepository { FakeReadLaterDao() },
            authManager = authManager,
            eventBus = bus,
            readLaterDelayMs = 0L,
        )

        val events = mutableListOf<MainStartupEvent>()
        val job = launch { vm.startupEvents.collect { events += it } }

        vm.checkBetaUpdate()
        val betaEvent = events.filterIsInstance<MainStartupEvent.BetaUpdateLoaded>().single()
        assertNull(betaEvent.version)

        job.cancel()
    }

    private fun FakeReadLaterDao() = InMemoryReadLaterDao()

    private fun createAuthManager(
        wanApi: WanApi,
        sessionStore: AuthSessionStore,
        eventBus: FlowEventBus<AppEvent>,
    ): AuthManager = createTestAuthManager(
        wanApi = wanApi,
        eventBus = eventBus,
        sessionStore = sessionStore,
    )

    private fun fakeWanApi(
        onGetSquareArticles: suspend (Int) -> WanResponse<PageDto<ArticleDto>> = { WanResponse(code = 0, data = PageDto(over = true)) },
        onShareArticle: suspend (String, String) -> WanResponse<Unit> = { _, _ -> WanResponse(code = 0, data = Unit) },
    ): WanApi = object : StubWanApi() {
        override suspend fun getSquareArticles(page: Int, pageSize: Int?): WanResponse<PageDto<ArticleDto>> =
            onGetSquareArticles(page)

        override suspend fun shareArticle(title: String, link: String): WanResponse<Unit> =
            onShareArticle(title, link)
    }

    private fun fakeDeveloperApi(
        onGetHomePageConfig: suspend () -> DevResponse<HomePageDto> = { DevResponse(code = 0, data = HomePageDto()) },
        onGetGrayConfig: suspend () -> DevResponse<GrayConfigDto> = { DevResponse(code = 0, data = GrayConfigDto()) },
        onGetAdvert: suspend () -> DevResponse<AdvertDto> = { DevResponse(code = 0, data = AdvertDto()) },
        onGetAppVersion: suspend () -> DevResponse<AppVersionDto> = { DevResponse(code = 0, data = AppVersionDto()) },
        onGetBetaUsers: suspend () -> DevResponse<List<BetaUserDto>> = { DevResponse(code = 0, data = emptyList()) },
        onGetBetaAppVersion: suspend () -> DevResponse<AppVersionDto> = { DevResponse(code = 0, data = AppVersionDto()) },
    ): DeveloperApi = object : DeveloperApi by unstubbedApi() {
        override suspend fun getHomePageConfig(): DevResponse<HomePageDto> = onGetHomePageConfig()
        override suspend fun getGrayConfig(): DevResponse<GrayConfigDto> = onGetGrayConfig()
        override suspend fun getAdvert(): DevResponse<AdvertDto> = onGetAdvert()
        override suspend fun getAppVersion(): DevResponse<AppVersionDto> = onGetAppVersion()
        override suspend fun getBetaUsers(): DevResponse<List<BetaUserDto>> = onGetBetaUsers()
        override suspend fun getBetaAppVersion(): DevResponse<AppVersionDto> = onGetBetaAppVersion()
    }
}
