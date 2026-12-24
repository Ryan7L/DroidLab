package per.goweii.wanandroid.feature.main

import androidx.fragment.app.FragmentActivity
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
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
import per.goweii.wanandroid.core.auth.BiometricPromptConfig
import per.goweii.wanandroid.core.auth.BiometricStatus
import per.goweii.wanandroid.core.auth.biometric.BiometricAuthenticator
import per.goweii.wanandroid.core.auth.biometric.BiometricCredentialStore
import per.goweii.wanandroid.core.auth.biometric.BiometricCryptoEngine
import per.goweii.wanandroid.core.auth.biometric.BiometricPromptOutcome
import per.goweii.wanandroid.core.auth.biometric.EncryptedBiometricPayload
import per.goweii.wanandroid.core.auth.biometric.StoredBiometricRecord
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
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.data.local.dao.ReadLaterDao
import per.goweii.wanandroid.data.local.model.ReadLaterModel
import per.goweii.wanandroid.feature.main.viewmodel.BookmarkViewModel
import per.goweii.wanandroid.feature.main.viewmodel.MainStartupEvent
import per.goweii.wanandroid.feature.main.viewmodel.MainViewModel
import per.goweii.wanandroid.feature.main.viewmodel.ShareArticleUiEvent
import per.goweii.wanandroid.feature.main.viewmodel.ShareArticleViewModel
import per.goweii.wanandroid.feature.main.viewmodel.UserArticleViewModel
import java.lang.reflect.Proxy
import javax.crypto.Cipher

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
    fun `UserArticleViewModel paginates 0-based and reacts to ArticleShared and ArticleDeleted`() =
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
            val vm = UserArticleViewModel(articleRepository = repo, eventBus = bus)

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
    fun `BookmarkViewModel observes ReadLaterRepository Flow reactively`() = runTest(testDispatcher) {
        val dao = FakeReadLaterDao()
        val repo = ReadLaterRepository { dao }
        val vm = BookmarkViewModel(repo)

        assertEquals(PageViewState.EMPTY, vm.uiState.value.viewState)
        repo.add("稍后阅读条目", "https://wanandroid.com/article/1")
        assertEquals(PageViewState.CONTENT, vm.uiState.value.viewState)
        assertEquals(1, vm.uiState.value.items.size)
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

    private class FakeReadLaterDao : ReadLaterDao {
        private val state = MutableStateFlow<List<ReadLaterModel>>(emptyList())

        override suspend fun insert(vararg mode: ReadLaterModel) {
            val current = state.value.associateBy { it.link }.toMutableMap()
            mode.forEach { current[it.link] = it }
            state.value = current.values.sortedByDescending { it.time }
        }

        override suspend fun delete(link: String) {
            state.value = state.value.filterNot { it.link == link }
        }

        override suspend fun deleteAll() {
            state.value = emptyList()
        }

        override suspend fun findAll(offset: Int, count: Int): List<ReadLaterModel> =
            state.value.drop(offset).take(count)

        override suspend fun findLately(count: Int): List<ReadLaterModel> = state.value.take(count)

        override suspend fun findByLink(link: String): List<ReadLaterModel> =
            state.value.filter { it.link == link }

        override fun observeAll(): Flow<List<ReadLaterModel>> = state

        override fun observeLately(count: Int): Flow<List<ReadLaterModel>> = state.map { it.take(count) }

        override fun observeExists(link: String): Flow<Boolean> =
            state.map { list -> list.any { it.link == link } }
    }

    private fun createAuthManager(
        wanApi: WanApi,
        sessionStore: AuthSessionStore,
        eventBus: FlowEventBus<AppEvent>,
    ): AuthManager = AuthManager(
        wanApi = wanApi,
        cookieJar = null,
        sessionStore = sessionStore,
        biometricAuthenticator = StubBiometricAuthenticator,
        biometricCryptoEngine = StubBiometricCryptoEngine,
        biometricCredentialStore = InMemoryBiometricCredentialStore(),
        eventBus = eventBus,
    )

    private fun fakeWanApi(
        onGetSquareArticles: suspend (Int) -> WanResponse<PageDto<ArticleDto>> = { WanResponse(code = 0, data = PageDto(over = true)) },
        onShareArticle: suspend (String, String) -> WanResponse<Unit> = { _, _ -> WanResponse(code = 0, data = Unit) },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        @Suppress("UNCHECKED_CAST")
        when (method.name) {
            "getSquareArticles" -> (onGetSquareArticles as Function2<Int, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args.last() as kotlin.coroutines.Continuation<Any?>)

            "shareArticle" -> (onShareArticle as Function3<String, String, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as String, args[1] as String, args.last() as kotlin.coroutines.Continuation<Any?>)

            else -> throw UnsupportedOperationException("Unexpected WanApi call: ${method.name}")
        }
    } as WanApi

    private fun fakeDeveloperApi(
        onGetHomePageConfig: suspend () -> DevResponse<HomePageDto> = { DevResponse(code = 0, data = HomePageDto()) },
        onGetGrayConfig: suspend () -> DevResponse<GrayConfigDto> = { DevResponse(code = 0, data = GrayConfigDto()) },
        onGetAdvert: suspend () -> DevResponse<AdvertDto> = { DevResponse(code = 0, data = AdvertDto()) },
        onGetAppVersion: suspend () -> DevResponse<AppVersionDto> = { DevResponse(code = 0, data = AppVersionDto()) },
        onGetBetaUsers: suspend () -> DevResponse<List<BetaUserDto>> = { DevResponse(code = 0, data = emptyList()) },
        onGetBetaAppVersion: suspend () -> DevResponse<AppVersionDto> = { DevResponse(code = 0, data = AppVersionDto()) },
    ): DeveloperApi = Proxy.newProxyInstance(
        DeveloperApi::class.java.classLoader,
        arrayOf(DeveloperApi::class.java),
    ) { _, method, args ->
        @Suppress("UNCHECKED_CAST")
        when (method.name) {
            "getHomePageConfig" -> (onGetHomePageConfig as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getGrayConfig" -> (onGetGrayConfig as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getAdvert" -> (onGetAdvert as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getAppVersion" -> (onGetAppVersion as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getBetaUsers" -> (onGetBetaUsers as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getBetaAppVersion" -> (onGetBetaAppVersion as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            else -> throw UnsupportedOperationException("Unexpected DeveloperApi call: ${method.name}")
        }
    } as DeveloperApi

    private class InMemorySessionStore(initial: AuthSession? = null) : AuthSessionStore {
        private var session: AuthSession? = initial
        override fun load(): AuthSession? = session
        override fun save(session: AuthSession) {
            this.session = session
        }

        override fun clear() {
            session = null
        }
    }

    private object StubBiometricAuthenticator : BiometricAuthenticator {
        override fun checkStatus(): BiometricStatus = BiometricStatus.NO_HARDWARE
        override suspend fun authenticate(
            activity: FragmentActivity,
            config: BiometricPromptConfig,
            cipher: Cipher,
        ): BiometricPromptOutcome = error("Not used")
    }

    private object StubBiometricCryptoEngine : BiometricCryptoEngine {
        override fun createEncryptCipher(): Cipher = error("Not used")
        override fun createDecryptCipher(iv: ByteArray): Cipher = error("Not used")
        override fun encrypt(cipher: Cipher, plainText: String): EncryptedBiometricPayload = error("Not used")
        override fun decrypt(cipher: Cipher, ciphertext: ByteArray): String = error("Not used")
        override fun deleteKey() = Unit
    }

    private class InMemoryBiometricCredentialStore : BiometricCredentialStore {
        private var record: StoredBiometricRecord? = null
        override fun hasCredentials(): Boolean = record != null
        override fun getBoundUsername(): String? = record?.username
        override fun load(): StoredBiometricRecord? = record
        override fun save(username: String, payload: EncryptedBiometricPayload) {
            record = StoredBiometricRecord(username, payload.iv, payload.ciphertext)
        }

        override fun clear() {
            record = null
        }
    }
}
