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
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.CoinInfoDto
import per.goweii.wanandroid.data.remote.dto.wan.CollectArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.FriendLinkDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.dto.wan.ShareArticlesDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.CollectionRepository
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionArticleViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionLinkViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.MineShareViewModel
import java.lang.reflect.Proxy
import javax.crypto.Cipher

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
    fun `MineShareViewModel paginates 1-based, deletes share, and refreshes on ArticleShared`() =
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
            val vm = MineShareViewModel(repo, ArticleRepository(api, bus), bus)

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

    private fun createAuthManager(
        api: WanApi,
        eventBus: FlowEventBus<AppEvent>,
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
        onGetCollectList: suspend (Int) -> WanResponse<PageDto<CollectArticleDto>> = { WanResponse(code = 0, data = PageDto(over = true)) },
        onUncollectFromMine: suspend (Int, Int) -> WanResponse<Unit> = { _, _ -> WanResponse(code = 0, data = Unit) },
        onGetCollectWebsites: suspend () -> WanResponse<List<FriendLinkDto>> = { WanResponse(code = 0, data = emptyList()) },
        onUpdateCollectWebsite: suspend (Int, String, String) -> WanResponse<FriendLinkDto> = { id, name, link ->
            WanResponse(code = 0, data = FriendLinkDto(id = id, name = name, link = link))
        },
        onDeleteCollectWebsite: suspend (Int) -> WanResponse<Unit> = { WanResponse(code = 0, data = Unit) },
        onGetMySharedArticles: suspend (Int) -> WanResponse<ShareArticlesDto> = { WanResponse(code = 0, data = ShareArticlesDto()) },
        onDeleteMySharedArticle: suspend (Int) -> WanResponse<Unit> = { WanResponse(code = 0, data = Unit) },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        @Suppress("UNCHECKED_CAST")
        when (method.name) {
            "getCollectList" -> (onGetCollectList as Function2<Int, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args.last() as kotlin.coroutines.Continuation<Any?>)

            "uncollectFromMine" -> (onUncollectFromMine as Function3<Int, Int, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args[1] as Int, args.last() as kotlin.coroutines.Continuation<Any?>)

            "getCollectWebsites" -> (onGetCollectWebsites as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "updateCollectWebsite" -> (onUpdateCollectWebsite as Function4<Int, String, String, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args[1] as String, args[2] as String, args.last() as kotlin.coroutines.Continuation<Any?>)

            "deleteCollectWebsite" -> (onDeleteCollectWebsite as Function2<Int, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args.last() as kotlin.coroutines.Continuation<Any?>)

            "getMySharedArticles" -> (onGetMySharedArticles as Function2<Int, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args.last() as kotlin.coroutines.Continuation<Any?>)

            "deleteMySharedArticle" -> (onDeleteMySharedArticle as Function2<Int, kotlin.coroutines.Continuation<Any?>, Any?>)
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
