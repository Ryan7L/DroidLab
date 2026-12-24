package per.goweii.wanandroid.feature.book

import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
import per.goweii.wanandroid.data.repository.ReadRecordRepository
import per.goweii.wanandroid.data.repository.TutorialProgressStore
import per.goweii.wanandroid.data.repository.TutorialRecentProgress
import per.goweii.wanandroid.data.repository.TutorialRepository
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.data.local.dao.ReadRecordDao
import per.goweii.wanandroid.data.local.model.ReadRecordModel
import per.goweii.wanandroid.feature.book.viewmodel.BookDetailsViewModel
import per.goweii.wanandroid.feature.book.viewmodel.BookUiEvent
import per.goweii.wanandroid.feature.book.viewmodel.BookViewModel
import java.io.IOException
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class BookViewModelTest {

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
    fun `book view model loads visible tutorials sorted by order and handles error retry`() = runTest {
        var fail = true
        val api = fakeWanApi(
            onGetTutorials = {
                if (fail) throw IOException("network error")
                WanResponse(
                    code = 0,
                    data = listOf(
                        ChapterDto(id = 2, name = "进阶教程", visible = 1, order = 20),
                        ChapterDto(id = 1, name = "入门教程", visible = 1, order = 10),
                        ChapterDto(id = 3, name = "隐藏教程", visible = 0, order = 1),
                    ),
                )
            },
        )
        val viewModel = BookViewModel(TutorialRepository(api, InMemoryProgressStore()))

        viewModel.loadInitialIfNeeded()
        assertEquals(PageViewState.ERROR, viewModel.uiState.value.viewState)
        assertTrue(viewModel.uiEvents.first() is BookUiEvent.Error)

        fail = false
        viewModel.retry()
        val state = viewModel.uiState.value
        assertEquals(PageViewState.CONTENT, state.viewState)
        assertEquals(listOf(1, 2), state.items.map { it.id })
    }

    @Test
    fun `book details view model paginates 0-based and reactively updates progress from Room Flow`() = runTest {
        val recordsFlow = MutableStateFlow(
            listOf(
                ReadRecordModel(
                    link = "https://wanandroid.com/blog/show/100",
                    title = "第一章",
                    time = 1000L,
                    lastTime = 2000L,
                    percent = 5000,
                ),
            ),
        )
        val requestedPages = mutableListOf<Int>()
        val api = fakeWanApi(
            onGetTutorialArticles = { page, cid, orderType ->
                assertEquals(548, cid)
                assertEquals(1, orderType)
                requestedPages += page
                when (page) {
                    0 -> WanResponse(
                        code = 0,
                        data = PageDto(
                            curPage = 1,
                            datas = listOf(
                                ArticleDto(
                                    id = 100,
                                    title = "第一章",
                                    link = "https://www.wanandroid.com/blog/show/100",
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
                                ArticleDto(
                                    id = 101,
                                    title = "第二章",
                                    link = "https://wanandroid.com/blog/show/101",
                                ),
                            ),
                            over = true,
                        ),
                    )
                }
            },
        )
        val viewModel = BookDetailsViewModel(
            bookId = 548,
            tutorialRepository = TutorialRepository(api, InMemoryProgressStore()),
            readRecordRepository = ReadRecordRepository { FakeReadRecordDao(recordsFlow) },
        )

        viewModel.loadInitialIfNeeded()
        assertEquals(PageViewState.CONTENT, viewModel.uiState.value.viewState)
        assertEquals(1, viewModel.uiState.value.items.size)
        // 验证 www.wanandroid.com 与 wanandroid.com 的阅读记录能自动对齐回显
        assertEquals(2000L, viewModel.uiState.value.items[0].lastReadTime)
        assertEquals(0.5f, viewModel.uiState.value.items[0].readPercent, 0.001f)

        // 加载下一页（0-based 第 1 页）
        val loadMoreResult = viewModel.loadMoreForPageRequest()
        assertEquals(PageResult.Success(hasMore = false), loadMoreResult)
        assertEquals(listOf(0, 1), requestedPages)
        assertEquals(2, viewModel.uiState.value.items.size)
        assertFalse(viewModel.uiState.value.hasMore)

        // Room Flow 发出新的阅读进度后，章节列表自动实时刷新
        recordsFlow.value = listOf(
            ReadRecordModel(
                link = "https://wanandroid.com/blog/show/100",
                title = "第一章",
                time = 1000L,
                lastTime = 5000L,
                percent = ReadRecordModel.MAX_PERCENT,
            ),
            ReadRecordModel(
                link = "https://wanandroid.com/blog/show/101",
                title = "第二章",
                time = 6000L,
                lastTime = 6000L,
                percent = 2500,
            ),
        )
        assertEquals(5000L, viewModel.uiState.value.items[0].lastReadTime)
        assertEquals(1.0f, viewModel.uiState.value.items[0].readPercent, 0.001f)
        assertEquals(6000L, viewModel.uiState.value.items[1].lastReadTime)
        assertEquals(0.25f, viewModel.uiState.value.items[1].readPercent, 0.001f)
    }

    private class InMemoryProgressStore : TutorialProgressStore {
        override fun loadRecent(): TutorialRecentProgress? = null
        override fun loadAll(): Map<Int, TutorialRecentProgress> = emptyMap()
        override fun saveRecent(progress: TutorialRecentProgress) = Unit
        override fun clear() = Unit
    }

    private class FakeReadRecordDao(
        private val flow: MutableStateFlow<List<ReadRecordModel>>,
    ) : ReadRecordDao {
        override suspend fun insert(vararg mode: ReadRecordModel) = Unit
        override suspend fun updateLastTime(link: String, lastTime: Long) = Unit
        override suspend fun updateTitle(link: String, title: String) = Unit
        override suspend fun updatePercent(link: String, percent: Int, lastTime: Long) = Unit
        override suspend fun findByLink(link: String): ReadRecordModel? = flow.value.firstOrNull { it.link == link }
        override suspend fun delete(link: String) = Unit
        override suspend fun deleteAll() = Unit
        override suspend fun findAll(offset: Int, count: Int): List<ReadRecordModel> = flow.value
        override suspend fun findByLinks(links: List<String>): List<ReadRecordModel> = flow.value.filter { it.link in links }
        override suspend fun deleteIfMaxCount(maxCount: Int) = Unit
        override fun observeAll(): Flow<List<ReadRecordModel>> = flow
        override fun observeByLink(link: String): Flow<ReadRecordModel?> = MutableStateFlow(null)
    }

    private fun fakeWanApi(
        onGetTutorials: suspend () -> WanResponse<List<ChapterDto>> = { WanResponse(code = 0, data = emptyList()) },
        onGetTutorialArticles: suspend (Int, Int, Int) -> WanResponse<PageDto<ArticleDto>> = { _, _, _ ->
            WanResponse(code = 0, data = PageDto(curPage = 1, over = true))
        },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        when (method.name) {
            "getTutorials" -> {
                @Suppress("UNCHECKED_CAST")
                val cont = args.last() as kotlin.coroutines.Continuation<WanResponse<List<ChapterDto>>>
                @Suppress("UNCHECKED_CAST")
                val fn = onGetTutorials as Function1<kotlin.coroutines.Continuation<WanResponse<List<ChapterDto>>>, Any?>
                fn.invoke(cont)
            }

            "getTutorialArticles" -> {
                val page = args[0] as Int
                val cid = args[1] as Int
                val orderType = args[2] as Int
                @Suppress("UNCHECKED_CAST")
                val cont = args.last() as kotlin.coroutines.Continuation<WanResponse<PageDto<ArticleDto>>>
                @Suppress("UNCHECKED_CAST")
                val fn = onGetTutorialArticles as Function4<Int, Int, Int, kotlin.coroutines.Continuation<WanResponse<PageDto<ArticleDto>>>, Any?>
                fn.invoke(page, cid, orderType, cont)
            }

            else -> throw UnsupportedOperationException("Unexpected WanApi call: ${method.name}")
        }
    } as WanApi
}
