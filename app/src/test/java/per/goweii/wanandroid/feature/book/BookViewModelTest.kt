package per.goweii.wanandroid.feature.book

import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import per.goweii.wanandroid.data.local.dao.ReadRecordDao
import per.goweii.wanandroid.data.local.model.ReadRecordModel
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.ChapterDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.ReadRecordRepository
import per.goweii.wanandroid.data.repository.TutorialProgressStore
import per.goweii.wanandroid.data.repository.TutorialRecentProgress
import per.goweii.wanandroid.data.repository.TutorialRepository
import per.goweii.wanandroid.feature.book.viewmodel.BookDetailViewModel
import per.goweii.wanandroid.feature.book.viewmodel.BookUiEvent
import per.goweii.wanandroid.feature.book.viewmodel.BookViewModel
import per.goweii.wanandroid.testing.InMemoryReadRecordDao
import per.goweii.wanandroid.testing.StubWanApi
import per.goweii.wanandroid.ui.state.PageViewState
import java.io.IOException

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
        val viewModel = BookDetailViewModel(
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

        // 验证筛选（全部 / 已学 / 未读）保留原始章节号，以及整体进度与最近阅读章节计算
        val fullState = viewModel.uiState.value
        assertEquals(1, fullState.learnedCount)
        assertEquals(1, fullState.unreadCount)
        assertEquals(63, fullState.overallProgressPercent)
        assertEquals(2, fullState.lastReadEntry?.chapterNumber)

        viewModel.selectFilter(per.goweii.wanandroid.feature.book.viewmodel.BookChapterFilter.LEARNED)
        assertEquals(listOf(1), viewModel.uiState.value.filteredEntries.map { it.chapterNumber })

        viewModel.selectFilter(per.goweii.wanandroid.feature.book.viewmodel.BookChapterFilter.UNREAD)
        assertEquals(listOf(2), viewModel.uiState.value.filteredEntries.map { it.chapterNumber })
    }

    @Test
    fun `recordChapterOpen persists progress and book view model surfaces it`() = runTest {
        val progressStore = InMemoryProgressStore()
        val api = fakeWanApi(
            onGetTutorials = {
                WanResponse(code = 0, data = listOf(ChapterDto(id = 548, name = "Kotlin 教程", visible = 1, order = 1)))
            },
            onGetTutorialArticles = { _, _, _ ->
                WanResponse(
                    code = 0,
                    data = PageDto(
                        curPage = 1,
                        datas = listOf(
                            ArticleDto(id = 100, title = "第一章", link = "https://wanandroid.com/blog/show/100"),
                            ArticleDto(id = 101, title = "第二章", link = "https://wanandroid.com/blog/show/101"),
                        ),
                        over = true,
                    ),
                )
            },
        )
        val repository = TutorialRepository(api, progressStore)
        val detailsVm = BookDetailViewModel(
            bookId = 548,
            tutorialRepository = repository,
            readRecordRepository = ReadRecordRepository { FakeReadRecordDao(MutableStateFlow(emptyList())) },
        )
        detailsVm.loadInitialIfNeeded()
        val secondEntry = detailsVm.uiState.value.filteredEntries[1]
        detailsVm.recordChapterOpen("Kotlin 教程", secondEntry)

        val bookVm = BookViewModel(repository)
        bookVm.loadInitialIfNeeded()
        assertEquals(2, bookVm.uiState.value.progressByBookId[548]?.chapterIndex)
        assertEquals(1, bookVm.uiState.value.readingCount)
        assertEquals(0, bookVm.uiState.value.doneCount)

        bookVm.selectFilter(per.goweii.wanandroid.feature.book.viewmodel.BookShelfFilter.READING)
        assertEquals(listOf(548), bookVm.uiState.value.filteredItems.map { it.id })

        bookVm.selectFilter(per.goweii.wanandroid.feature.book.viewmodel.BookShelfFilter.DONE)
        assertTrue(bookVm.uiState.value.filteredItems.isEmpty())
    }

    @Test
    fun `BookDetailViewModel keeps overall progress stable across pagination using totalCount`() = runTest {
        val progressStore = InMemoryProgressStore()
        val allChapters = (1..40).map { i ->
            ArticleDto(id = i, title = "第 $i 节", link = "https://wanandroid.com/blog/show/$i")
        }
        val readRecords = (1..20).map { i ->
            ReadRecordModel(
                link = "https://wanandroid.com/blog/show/$i",
                title = "第 $i 节",
                time = i.toLong(),
                lastTime = i.toLong(),
                percent = ReadRecordModel.MAX_PERCENT,
            )
        }
        val api = fakeWanApi(
            onGetTutorialArticles = { page, _, _ ->
                val slice = if (page == 0) allChapters.subList(0, 20) else allChapters.subList(20, 40)
                WanResponse(
                    code = 0,
                    data = PageDto(
                        curPage = page + 1,
                        datas = slice,
                        over = page >= 1,
                        total = 40,
                    ),
                )
            },
        )
        val repository = TutorialRepository(api, progressStore)
        val vm = BookDetailViewModel(
            bookId = 548,
            tutorialRepository = repository,
            readRecordRepository = ReadRecordRepository { FakeReadRecordDao(MutableStateFlow(readRecords)) },
        )
        vm.bindBookTitle("Android 进阶")
        vm.loadInitialIfNeeded()

        val page1 = vm.uiState.value
        assertEquals(40, page1.knownTotalCount)
        assertEquals(20, page1.learnedCount)
        assertEquals(50, page1.overallProgressPercent)
        assertTrue(page1.hasMore)
        assertEquals(50, progressStore.loadAll()[548]?.overallPercent)
        assertEquals(40, progressStore.loadAll()[548]?.totalChapters)

        assertEquals(PageResult.Success(hasMore = false), vm.loadMoreForPageRequest())
        val page2 = vm.uiState.value
        assertEquals(40, page2.knownTotalCount)
        assertEquals(20, page2.learnedCount)
        assertEquals(50, page2.overallProgressPercent)
        assertFalse(page2.hasMore)
    }

    @Test
    fun `BookDetailViewModel reopening completed tutorial keeps full progress when only first page loaded`() = runTest {
        val progressStore = InMemoryProgressStore()
        progressStore.saveRecent(
            TutorialRecentProgress(
                tutorialId = 548,
                tutorialName = "Android 进阶",
                chapterTitle = "第 40 节",
                chapterUrl = "https://wanandroid.com/blog/show/40",
                chapterIndex = 40,
                totalChapters = 40,
                learnedChapters = 40,
                overallPercent = 100,
                isCompleted = true,
            ),
        )
        val allChapters = (1..40).map { i ->
            ArticleDto(id = i, title = "第 $i 节", link = "https://wanandroid.com/blog/show/$i")
        }
        val readRecords = (1..40).map { i ->
            ReadRecordModel(
                link = "https://wanandroid.com/blog/show/$i",
                title = "第 $i 节",
                time = i.toLong(),
                lastTime = i.toLong(),
                percent = ReadRecordModel.MAX_PERCENT,
            )
        }
        val api = fakeWanApi(
            onGetTutorialArticles = { page, _, _ ->
                val slice = allChapters.subList(0, 20)
                WanResponse(
                    code = 0,
                    data = PageDto(curPage = page + 1, datas = slice, over = false, total = 40),
                )
            },
        )
        val vm = BookDetailViewModel(
            bookId = 548,
            tutorialRepository = TutorialRepository(api, progressStore),
            readRecordRepository = ReadRecordRepository { FakeReadRecordDao(MutableStateFlow(readRecords)) },
        )

        vm.loadInitialIfNeeded()

        val stored = progressStore.loadAll()[548]
        assertEquals(40, stored?.learnedChapters)
        assertEquals(100, stored?.overallPercent)
        assertTrue(stored?.isCompleted == true)
    }

    private class InMemoryProgressStore : TutorialProgressStore {
        private val map = linkedMapOf<Int, TutorialRecentProgress>()
        override fun loadRecent(): TutorialRecentProgress? = map.values.maxByOrNull { it.updatedAtMs }
        override fun loadAll(): Map<Int, TutorialRecentProgress> = map.toMap()
        override fun saveRecent(progress: TutorialRecentProgress) {
            map[progress.tutorialId] = progress
        }
        override fun clear() {
            map.clear()
        }
    }

    private fun FakeReadRecordDao(
        flow: MutableStateFlow<List<ReadRecordModel>>,
    ): ReadRecordDao = InMemoryReadRecordDao(flow)

    private fun fakeWanApi(
        onGetTutorials: suspend () -> WanResponse<List<ChapterDto>> = { WanResponse(code = 0, data = emptyList()) },
        onGetTutorialArticles: suspend (Int, Int, Int) -> WanResponse<PageDto<ArticleDto>> = { _, _, _ ->
            WanResponse(code = 0, data = PageDto(curPage = 1, over = true))
        },
    ): WanApi = object : StubWanApi() {
        override suspend fun getTutorials(): WanResponse<List<ChapterDto>> = onGetTutorials()

        override suspend fun getTutorialArticles(
            page: Int,
            chapterId: Int,
            orderType: Int,
            pageSize: Int?,
        ): WanResponse<PageDto<ArticleDto>> = onGetTutorialArticles(page, chapterId, orderType)
    }
}
