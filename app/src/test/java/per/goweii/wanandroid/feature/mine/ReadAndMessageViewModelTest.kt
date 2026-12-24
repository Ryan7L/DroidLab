package per.goweii.wanandroid.feature.mine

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
import per.goweii.wanandroid.data.remote.dto.wan.MessageDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.MessageRepository
import per.goweii.wanandroid.data.repository.ReadLaterRepository
import per.goweii.wanandroid.data.repository.ReadRecordRepository
import per.goweii.wanandroid.domain.model.wan.MessageModel
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.data.local.dao.ReadLaterDao
import per.goweii.wanandroid.data.local.dao.ReadRecordDao
import per.goweii.wanandroid.data.local.model.ReadLaterModel
import per.goweii.wanandroid.data.local.model.ReadRecordModel
import per.goweii.wanandroid.feature.mine.viewmodel.MessageListViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.ReadLaterViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.ReadRecordViewModel
import java.lang.reflect.Proxy
import javax.crypto.Cipher

@OptIn(ExperimentalCoroutinesApi::class)
class ReadAndMessageViewModelTest {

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
    fun `ReadLaterViewModel reacts to Flow emissions and supports single and bulk delete`() =
        runTest(testDispatcher) {
            val dao = FakeReadLaterDao()
            val repo = ReadLaterRepository { dao }
            val vm = ReadLaterViewModel(repo)

            assertEquals(PageViewState.EMPTY, vm.uiState.value.viewState)

            repo.add("Kotlin 协程", "https://kotlinlang.org")
            repo.add("Android Room", "https://developer.android.com/room")
            assertEquals(PageViewState.CONTENT, vm.uiState.value.viewState)
            assertEquals(2, vm.uiState.value.items.size)

            vm.remove("https://kotlinlang.org")
            assertEquals(listOf("https://developer.android.com/room"), vm.uiState.value.items.map { it.link })

            vm.removeAll()
            assertEquals(PageViewState.EMPTY, vm.uiState.value.viewState)
            assertTrue(vm.uiState.value.items.isEmpty())
        }

    @Test
    fun `ReadRecordViewModel reacts to progress updates and supports delete`() =
        runTest(testDispatcher) {
            val dao = FakeReadRecordDao()
            val repo = ReadRecordRepository { dao }
            val vm = ReadRecordViewModel(repo)

            assertEquals(PageViewState.EMPTY, vm.uiState.value.viewState)

            repo.addOrUpdate("初读标题", "https://example.com/1")
            repo.updatePercent("https://example.com/1", 6500)
            assertEquals(PageViewState.CONTENT, vm.uiState.value.viewState)
            assertEquals(6500, vm.uiState.value.items.single().percent)

            vm.remove("https://example.com/1")
            assertEquals(PageViewState.EMPTY, vm.uiState.value.viewState)
        }

    @Test
    fun `MessageListViewModel paginates 1-based and syncs deletion across unread and read tabs`() =
        runTest(testDispatcher) {
            val unreadPages = mutableListOf<Int>()
            val readPages = mutableListOf<Int>()
            val deletedIds = mutableListOf<Int>()
            val bus = FlowEventBus<AppEvent>()

            val api = fakeWanApi(
                onGetUnreadMessages = { page ->
                    unreadPages += page
                    WanResponse(
                        code = 0,
                        data = PageDto(
                            curPage = 1,
                            datas = listOf(
                                MessageDto(id = 10, tag = "评论", fromUser = "Alice", title = "回复了你", fullLink = "https://wanandroid.com/wenda/show/1"),
                                MessageDto(id = 11, tag = "点赞", fromUser = "Bob", title = "赞了你的回答", fullLink = "https://wanandroid.com/wenda/show/2"),
                            ),
                            over = true,
                        ),
                    )
                },
                onGetReadMessages = { page ->
                    readPages += page
                    when (page) {
                        1 -> WanResponse(
                            code = 0,
                            data = PageDto(
                                curPage = 1,
                                datas = listOf(
                                    MessageDto(id = 10, tag = "评论", fromUser = "Alice", title = "回复了你", fullLink = "https://wanandroid.com/wenda/show/1"),
                                ),
                                over = false,
                            ),
                        )

                        else -> WanResponse(
                            code = 0,
                            data = PageDto(
                                curPage = 2,
                                datas = listOf(
                                    MessageDto(id = 20, tag = "系统", fromUser = "Admin", title = "系统通知", fullLink = "https://wanandroid.com"),
                                ),
                                over = true,
                            ),
                        )
                    }
                },
                onDeleteMessage = { id ->
                    deletedIds += id
                    WanResponse(code = 0, data = Unit)
                },
            )

            val repo = MessageRepository(createAuthManager(api, bus), api, bus)
            val unreadVm = MessageListViewModel(unreadOnly = true, messageRepository = repo, eventBus = bus)
            val readVm = MessageListViewModel(unreadOnly = false, messageRepository = repo, eventBus = bus)

            val events = mutableListOf<AppEvent>()
            val collector = launch { bus.events.collect { events += it } }

            unreadVm.loadInitialIfNeeded()
            readVm.loadInitialIfNeeded()

            assertEquals(listOf(1), unreadPages)
            assertEquals(listOf(1), readPages)
            assertTrue(events.any { it is AppEvent.MessageUnreadUpdated })

            assertEquals(PageResult.Success(hasMore = false), readVm.loadMoreForPageRequest())
            assertEquals(listOf(1, 2), readPages)
            assertEquals(listOf(10, 20), readVm.uiState.value.items.map { it.id })

            // 在已读 Tab 删除 id=10，应同时从未读 Tab 移除
            readVm.deleteMessage(readVm.uiState.value.items.first())
            assertEquals(listOf(10), deletedIds)
            assertEquals(listOf(20), readVm.uiState.value.items.map { it.id })
            assertEquals(listOf(11), unreadVm.uiState.value.items.map { it.id })
            assertTrue(events.any { it is AppEvent.MessageDeleted && it.messageId == 10 })

            collector.cancel()
        }

    @Test
    fun `MessageModel buildTargetLink falls back to link when fullLink is blank`() {
        val model = MessageModel(
            id = 1,
            category = 1,
            date = 0L,
            fromUser = "Tester",
            fromUserId = 7,
            fullLink = "",
            isRead = false,
            link = "https://wanandroid.com/wenda/show/100",
            rawMessage = "内容",
            displayMessage = "内容",
            niceDate = "刚刚",
            tag = "新回复",
            title = "评论了你",
            userId = 2,
        )
        assertEquals("https://wanandroid.com/wenda/show/100", model.buildTargetLink())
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

        override suspend fun findLately(count: Int): List<ReadLaterModel> =
            state.value.take(count)

        override suspend fun findByLink(link: String): List<ReadLaterModel> =
            state.value.filter { it.link == link }

        override fun observeAll(): Flow<List<ReadLaterModel>> = state

        override fun observeLately(count: Int): Flow<List<ReadLaterModel>> =
            state.map { it.take(count) }

        override fun observeExists(link: String): Flow<Boolean> =
            state.map { list -> list.any { it.link == link } }
    }

    private class FakeReadRecordDao : ReadRecordDao {
        private val state = MutableStateFlow<List<ReadRecordModel>>(emptyList())

        override suspend fun insert(vararg mode: ReadRecordModel) {
            val current = state.value.associateBy { it.link }.toMutableMap()
            mode.forEach { current[it.link] = it }
            state.value = current.values.sortedByDescending { it.lastTime }
        }

        override suspend fun updateLastTime(link: String, lastTime: Long) {
            state.value = state.value.map {
                if (it.link == link) it.copy(lastTime = lastTime) else it
            }.sortedByDescending { it.lastTime }
        }

        override suspend fun updateTitle(link: String, title: String) {
            state.value = state.value.map {
                if (it.link == link) it.copy(title = title) else it
            }
        }

        override suspend fun updatePercent(link: String, percent: Int, lastTime: Long) {
            state.value = state.value.map {
                if (it.link == link && it.percent < percent) {
                    it.copy(percent = percent, lastTime = lastTime)
                } else {
                    it
                }
            }.sortedByDescending { it.lastTime }
        }

        override suspend fun findByLink(link: String): ReadRecordModel? =
            state.value.firstOrNull { it.link == link }

        override suspend fun delete(link: String) {
            state.value = state.value.filterNot { it.link == link }
        }

        override suspend fun deleteAll() {
            state.value = emptyList()
        }

        override suspend fun findAll(offset: Int, count: Int): List<ReadRecordModel> =
            state.value.drop(offset).take(count)

        override suspend fun findByLinks(links: List<String>): List<ReadRecordModel> =
            state.value.filter { it.link in links }

        override suspend fun deleteIfMaxCount(maxCount: Int) {
            state.value = state.value.take(maxCount)
        }

        override fun observeAll(): Flow<List<ReadRecordModel>> = state

        override fun observeByLink(link: String): Flow<ReadRecordModel?> =
            state.map { list -> list.firstOrNull { it.link == link } }
    }

    private fun createAuthManager(
        wanApi: WanApi,
        eventBus: FlowEventBus<AppEvent>,
    ): AuthManager = AuthManager(
        wanApi = wanApi,
        cookieJar = null,
        sessionStore = InMemorySessionStore(),
        biometricAuthenticator = StubBiometricAuthenticator,
        biometricCryptoEngine = StubBiometricCryptoEngine,
        biometricCredentialStore = InMemoryBiometricCredentialStore(),
        eventBus = eventBus,
    )

    private fun fakeWanApi(
        onGetUnreadMessages: suspend (Int) -> WanResponse<PageDto<MessageDto>> = { WanResponse(code = 0, data = PageDto(over = true)) },
        onGetReadMessages: suspend (Int) -> WanResponse<PageDto<MessageDto>> = { WanResponse(code = 0, data = PageDto(over = true)) },
        onDeleteMessage: suspend (Int) -> WanResponse<Unit> = { WanResponse(code = 0, data = Unit) },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        @Suppress("UNCHECKED_CAST")
        when (method.name) {
            "getUnreadMessages" -> (onGetUnreadMessages as Function2<Int, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args.last() as kotlin.coroutines.Continuation<Any?>)

            "getReadMessages" -> (onGetReadMessages as Function2<Int, kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args[0] as Int, args.last() as kotlin.coroutines.Continuation<Any?>)

            "deleteMessage" -> (onDeleteMessage as Function2<Int, kotlin.coroutines.Continuation<Any?>, Any?>)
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
