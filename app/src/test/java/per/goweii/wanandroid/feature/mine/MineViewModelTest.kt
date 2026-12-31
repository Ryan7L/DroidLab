package per.goweii.wanandroid.feature.mine

import androidx.fragment.app.FragmentActivity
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
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.AuthDto
import per.goweii.wanandroid.data.remote.dto.wan.CoinInfoDto
import per.goweii.wanandroid.data.remote.dto.wan.CoinRecordDto
import per.goweii.wanandroid.data.remote.dto.wan.CollectArticleInfoDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.dto.wan.UserInfoDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.MineRepository
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.feature.mine.viewmodel.CoinTab
import per.goweii.wanandroid.feature.mine.viewmodel.CoinViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.MineViewModel
import java.lang.reflect.Proxy
import javax.crypto.Cipher

@OptIn(ExperimentalCoroutinesApi::class)
class MineViewModelTest {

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
    fun `MineViewModel reacts to login, refreshes userInfo and unread count, and resets on logout`() =
        runTest(testDispatcher) {
            var unread = 3
            val bus = FlowEventBus<AppEvent>()
            val api = fakeWanApi(
                onLogin = { username, _ -> WanResponse(code = 0, data = AuthDto(id = 7, username = username)) },
                onGetUserInfo = {
                    WanResponse(
                        code = 0,
                        data = UserInfoDto(
                            coinInfo = CoinInfoDto(userId = 7, username = "alice", coinCount = 888, level = 9, rank = "42"),
                            collectArticleInfo = CollectArticleInfoDto(count = 10),
                            userInfo = AuthDto(id = 7, username = "alice"),
                        ),
                    )
                },
                onGetUnreadCount = { WanResponse(code = 0, data = unread) },
                onLogout = { WanResponse(code = 0, data = Unit) },
            )
            val authManager = createAuthManager(api, bus)
            val mineRepository = MineRepository(authManager = authManager, wanApi = api)
            val vm = MineViewModel(authManager = authManager, mineRepository = mineRepository, eventBus = bus)

            val unreadEvents = mutableListOf<Int>()
            val collector = launch {
                bus.events.collect { event ->
                    if (event is AppEvent.MessageUnreadCountChanged) {
                        unreadEvents += event.count
                    }
                }
            }

            assertFalse(vm.uiState.value.isLoggedIn)

            authManager.login("alice", "123456")
            val loggedIn = vm.uiState.value
            assertTrue(loggedIn.isLoggedIn)
            assertEquals("alice", loggedIn.username)
            assertEquals(888, loggedIn.coinCount)
            assertEquals(9, loggedIn.level)
            assertEquals("42", loggedIn.rank)
            assertEquals(3, loggedIn.unreadCount)
            assertEquals(listOf(3), unreadEvents)

            // 收到消息已读事件后重新拉取未读数
            unread = 0
            bus.tryPost(AppEvent.MessageUnreadUpdated)
            assertEquals(0, vm.uiState.value.unreadCount)
            assertEquals(listOf(3, 0), unreadEvents)

            // 退出登录后状态清空并同步清零角标
            authManager.logout()
            val loggedOut = vm.uiState.value
            assertFalse(loggedOut.isLoggedIn)
            assertNull(loggedOut.coinCount)
            assertEquals(0, loggedOut.unreadCount)
            collector.cancel()
        }

    @Test
    fun `CoinViewModel loads total coin and 1-based coin records with safe desc parsing`() =
        runTest(testDispatcher) {
            val pages = mutableListOf<Int>()
            val api = fakeWanApi(
                onGetMyCoinInfo = { WanResponse(code = 0, data = CoinInfoDto(userId = 7, coinCount = 520)) },
                onGetCoinList = { page ->
                    pages += page
                    when (page) {
                        1 -> WanResponse(
                            code = 0,
                            data = PageDto(
                                curPage = 1,
                                datas = listOf(
                                    CoinRecordDto(
                                        id = 1,
                                        coinCount = 12,
                                        desc = "2026-12-23 09:00:00 签到 , 积分：10 + 2",
                                    ),
                                ),
                                over = false,
                            ),
                        )

                        else -> WanResponse(
                            code = 0,
                            data = PageDto(
                                curPage = 2,
                                datas = listOf(
                                    CoinRecordDto(
                                        id = 2,
                                        coinCount = 20,
                                        desc = "异常格式无空格",
                                        reason = "分享文章",
                                    ),
                                ),
                                over = true,
                            ),
                        )
                    }
                },
            )
            val authManager = createAuthManager(api)
            authManager.login("alice", "123456")
            val vm = CoinViewModel(MineRepository(authManager = authManager, wanApi = api))

            vm.loadInitialIfNeeded(per.goweii.wanandroid.feature.mine.viewmodel.CoinTab.RECORD)
            val first = vm.uiState.value
            assertEquals(520, first.myCoinInfo?.coinCount)
            assertEquals(PageViewState.CONTENT, first.activeViewState)
            assertEquals("2026-12-23 09:00:00", first.recordItems.first().time)
            assertEquals("签到积分10+2", first.recordItems.first().title)

            val more = vm.loadMoreForPageRequest()
            assertEquals(PageResult.Success(hasMore = false), more)
            assertEquals(listOf(1, 2), pages)
            assertEquals("分享文章", vm.uiState.value.recordItems.last().title)
            authManager.handleAuthExpired()
            assertTrue(vm.uiState.value.recordItems.isEmpty())
            assertEquals(null, vm.uiState.value.myCoinInfo)
            assertEquals(null, vm.uiState.value.heroStats)
            assertEquals(PageViewState.EMPTY, vm.uiState.value.activeViewState)
            authManager.login("alice", "123456")
            assertEquals(listOf(1, 2, 1), pages)
            assertEquals(520, vm.uiState.value.myCoinInfo?.coinCount)
        }

    @Test
    fun `CoinViewModel paginates 1-based leaderboard and exposes maxCoinCount`() =
        runTest(testDispatcher) {
            val pages = mutableListOf<Int>()
            val api = fakeWanApi(
                onGetMyCoinInfo = { WanResponse(code = 0, data = CoinInfoDto(userId = 7, coinCount = 520)) },
                onGetCoinRank = { page ->
                    pages += page
                    when (page) {
                        1 -> WanResponse(
                            code = 0,
                            data = PageDto(
                                curPage = 1,
                                datas = listOf(
                                    CoinInfoDto(userId = 1, username = "Top1", coinCount = 10000, rank = "1"),
                                    CoinInfoDto(userId = 2, username = "Top2", coinCount = 8000, rank = "2"),
                                ),
                                over = false,
                            ),
                        )

                        else -> WanResponse(
                            code = 0,
                            data = PageDto(
                                curPage = 2,
                                datas = listOf(
                                    CoinInfoDto(userId = 3, username = "Top3", coinCount = 5000, rank = "3"),
                                ),
                                over = true,
                            ),
                        )
                    }
                },
            )
            val authManager = createAuthManager(api)
            val vm = CoinViewModel(MineRepository(authManager = authManager, wanApi = api))

            vm.loadInitialIfNeeded(CoinTab.RANK)
            assertEquals(PageViewState.CONTENT, vm.uiState.value.activeViewState)
            assertEquals(10000, vm.uiState.value.rankItems.first().coinCount)
            assertEquals(listOf(1, 2), vm.uiState.value.rankItems.map { it.userId })

            val more = vm.loadMoreForPageRequest()
            assertEquals(PageResult.Success(hasMore = false), more)
            assertEquals(listOf(1, 2), pages)
            assertEquals(listOf(1, 2, 3), vm.uiState.value.rankItems.map { it.userId })
        }

    private fun createAuthManager(
        api: WanApi,
        eventBus: FlowEventBus<AppEvent> = FlowEventBus(),
    ): AuthManager = AuthManager(
        wanApi = api,
        cookieJar = null,
        sessionStore = InMemorySessionStore(),
        biometricAuthenticator = StubBiometricAuthenticator,
        biometricCryptoEngine = StubBiometricCryptoEngine,
        biometricCredentialStore = InMemoryBiometricCredentialStore(),
        eventBus = eventBus,
    )

    private fun fakeWanApi(
        onLogin: suspend (String, String) -> WanResponse<AuthDto> = { _, _ -> WanResponse(code = 0, data = AuthDto()) },
        onLogout: suspend () -> WanResponse<Unit> = { WanResponse(code = 0, data = Unit) },
        onGetUserInfo: suspend () -> WanResponse<UserInfoDto> = { WanResponse(code = 0, data = UserInfoDto()) },
        onGetUnreadCount: suspend () -> WanResponse<Int> = { WanResponse(code = 0, data = 0) },
        onGetMyCoinInfo: suspend () -> WanResponse<CoinInfoDto> = { WanResponse(code = 0, data = CoinInfoDto()) },
        onGetCoinList: suspend (Int) -> WanResponse<PageDto<CoinRecordDto>> = { WanResponse(code = 0, data = PageDto(over = true)) },
        onGetCoinRank: suspend (Int) -> WanResponse<PageDto<CoinInfoDto>> = { WanResponse(code = 0, data = PageDto(over = true)) },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        @Suppress("UNCHECKED_CAST")
        when (method.name) {
            "login" -> (onLogin as Function3<String, String, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as String, args[1] as String, args.last() as kotlin.coroutines.Continuation<Any?>)

            "logout" -> (onLogout as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getUserInfo" -> (onGetUserInfo as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getUnreadMessageCount" -> (onGetUnreadCount as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getMyCoinInfo" -> (onGetMyCoinInfo as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getCoinList" -> (onGetCoinList as Function2<Int, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args.last() as kotlin.coroutines.Continuation<Any?>)

            "getCoinRank" -> (onGetCoinRank as Function2<Int, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args.last() as kotlin.coroutines.Continuation<Any?>)

            else -> throw UnsupportedOperationException("Unexpected WanApi call: ${method.name}")
        }
    } as WanApi

    private class InMemorySessionStore : AuthSessionStore {
        private var session: AuthSession? = null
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
