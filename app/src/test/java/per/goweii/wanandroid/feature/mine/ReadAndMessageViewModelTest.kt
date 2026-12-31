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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.MessageDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.MessageRepository
import per.goweii.wanandroid.data.repository.ReadLaterRepository
import per.goweii.wanandroid.data.repository.ReadRecordRepository
import per.goweii.wanandroid.domain.model.wan.MessageModel
import per.goweii.wanandroid.feature.mine.viewmodel.MessageListViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.ReadLaterViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.ReadRecordViewModel
import per.goweii.wanandroid.testing.InMemoryReadLaterDao
import per.goweii.wanandroid.testing.InMemoryReadRecordDao
import per.goweii.wanandroid.testing.StubWanApi
import per.goweii.wanandroid.testing.createSignedInTestAuthManager
import per.goweii.wanandroid.ui.state.PageViewState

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
    fun `ReadRecordRepository concurrent addOrUpdate avoids conflict and preserves firstTime and maxProgress`() =
        runTest(testDispatcher) {
            var now = 1_000L
            val dao = FakeReadRecordDao()
            val repo = ReadRecordRepository(daoProvider = { dao }, clockMs = { now })

            // 首次写入与并发重复写入同一链接不会抛主键冲突
            repo.addOrUpdate("初版标题", "https://example.com/same", maxCount = 2)
            now = 2_000L
            repo.updatePercent("https://example.com/same", 7500)

            now = 3_000L
            val job1 = launch { repo.addOrUpdate("", "https://example.com/same", maxCount = 2) }
            val job2 = launch { repo.addOrUpdate("更新后标题", "https://example.com/same", maxCount = 2) }
            job1.join()
            job2.join()

            val record = repo.findByLink("https://example.com/same")!!
            assertEquals(1, dao.state.value.size)
            assertEquals(1_000L, record.time)
            assertEquals(3_000L, record.lastTime)
            assertEquals(7500, record.percent)
            assertEquals("更新后标题", record.title)

            // maxCount 裁剪生效
            now = 4_000L
            repo.addOrUpdate("文章2", "https://example.com/2", maxCount = 2)
            now = 5_000L
            repo.addOrUpdate("文章3", "https://example.com/3", maxCount = 2)
            assertEquals(2, dao.state.value.size)
            assertEquals(listOf("https://example.com/3", "https://example.com/2"), dao.state.value.map { it.link })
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

            val auth = createAuthManager(api, bus)
            val repo = MessageRepository(auth, api, bus)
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

            auth.handleAuthExpired()
            assertTrue(unreadVm.uiState.value.items.isEmpty())
            assertTrue(readVm.uiState.value.items.isEmpty())
            assertEquals(0, unreadVm.uiState.value.totalCount)
            assertEquals(0, readVm.uiState.value.totalCount)
            unreadVm.refreshForPageRequest()
            assertEquals(listOf(1), unreadPages)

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

    @Test
    fun `MessageListViewModel deleteMessage decrements totalCount once and refills empty page`() =
        runTest(testDispatcher) {
            val bus = FlowEventBus<AppEvent>()
            var fetchCalls = 0
            val api = fakeWanApi(
                onGetReadMessages = { _ ->
                    fetchCalls++
                    val items = if (fetchCalls == 1) {
                        listOf(MessageDto(id = 10, tag = "评论", fromUser = "A", title = "T1", fullLink = "https://wanandroid.com/1"))
                    } else {
                        listOf(MessageDto(id = 20, tag = "系统", fromUser = "B", title = "T2", fullLink = "https://wanandroid.com/2"))
                    }
                    WanResponse(
                        code = 0,
                        data = PageDto(
                            curPage = 1,
                            datas = items,
                            over = fetchCalls >= 2,
                            total = if (fetchCalls == 1) 10 else 9,
                        ),
                    )
                },
                onDeleteMessage = { WanResponse(code = 0, data = Unit) },
            )
            val repo = MessageRepository(createAuthManager(api, bus), api, bus)
            val vm = MessageListViewModel(unreadOnly = false, messageRepository = repo, eventBus = bus)

            vm.loadInitialIfNeeded()
            assertEquals(10, vm.uiState.value.totalCount)
            assertEquals(1, fetchCalls)

            // Deleting the only item on page 1 while hasMore=true must decrement once and trigger refill
            vm.deleteMessage(vm.uiState.value.items.first())
            assertEquals(2, fetchCalls)
            assertEquals(listOf(20), vm.uiState.value.items.map { it.id })
            assertEquals(9, vm.uiState.value.totalCount)
        }

    private fun FakeReadLaterDao() = InMemoryReadLaterDao()

    private fun FakeReadRecordDao() = InMemoryReadRecordDao()

    private fun createAuthManager(
        wanApi: WanApi,
        eventBus: FlowEventBus<AppEvent>,
    ): AuthManager = createSignedInTestAuthManager(wanApi, eventBus)

    private fun fakeWanApi(
        onGetUnreadMessages: suspend (Int) -> WanResponse<PageDto<MessageDto>> = { WanResponse(code = 0, data = PageDto(over = true)) },
        onGetReadMessages: suspend (Int) -> WanResponse<PageDto<MessageDto>> = { WanResponse(code = 0, data = PageDto(over = true)) },
        onDeleteMessage: suspend (Int) -> WanResponse<Unit> = { WanResponse(code = 0, data = Unit) },
    ): WanApi = object : StubWanApi() {
        override suspend fun getUnreadMessages(page: Int, pageSize: Int?): WanResponse<PageDto<MessageDto>> =
            onGetUnreadMessages(page)

        override suspend fun getReadMessages(page: Int, pageSize: Int?): WanResponse<PageDto<MessageDto>> =
            onGetReadMessages(page)

        override suspend fun deleteMessage(id: Int): WanResponse<Unit> =
            onDeleteMessage(id)
    }
}
