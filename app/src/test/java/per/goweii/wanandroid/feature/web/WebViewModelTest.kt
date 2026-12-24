package per.goweii.wanandroid.feature.web

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.ReadLaterRepository
import per.goweii.wanandroid.data.repository.ReadRecordRepository
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.web.state.ArticleCollectStore
import per.goweii.wanandroid.data.local.dao.ReadLaterDao
import per.goweii.wanandroid.data.local.dao.ReadRecordDao
import per.goweii.wanandroid.data.local.model.ReadLaterModel
import per.goweii.wanandroid.data.local.model.ReadRecordModel
import per.goweii.wanandroid.core.web.state.ArticleActionDelegate
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class WebViewModelTest {

    private val mainDispatcher = UnconfinedTestDispatcher()
    private lateinit var storeScope: CoroutineScope

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        storeScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun logicalUrlComparisonHandlesSchemeWwwFragmentCaseAndQuery() {
        assertTrue(WebViewModel.isSameLogicalUrl("http://wanandroid.com/blog/1", "https://wanandroid.com/blog/1"))
        assertTrue(WebViewModel.isSameLogicalUrl("https://www.wanandroid.com/blog/1/", "https://wanandroid.com/blog/1"))
        assertTrue(WebViewModel.isSameLogicalUrl("https://wanandroid.com/blog/1", "https://wanandroid.com/blog/1#sec2"))
        assertFalse(WebViewModel.isSameLogicalUrl("https://example.com/Post", "https://example.com/post"))
        assertFalse(WebViewModel.isSameLogicalUrl("https://example.com/blog?id=1", "https://example.com/blog?id=2"))
    }

    @Test
    fun blockedAddressBarNavigationPreservesCurrentPageIdentity() = runTest {
        val fakeRecordDao = FakeReadRecordDao()
        val vm = createViewModel(recordDao = fakeRecordDao)
        val urlA = "https://www.wanandroid.com/article/100"
        val urlB = "https://blocked.example.com/evil"

        vm.initialize(url = urlA, title = "文章 A", articleId = 100, collectId = -1, collected = false)
        vm.onPageFinished(urlA, "文章 A")

        vm.onAddressSubmitted(urlB)
        assertEquals(urlB, vm.uiState.value.pendingUrl)
        assertEquals(urlA, vm.uiState.value.currentUrl)

        vm.onNavigationBlocked(urlB)
        assertNull(vm.uiState.value.pendingUrl)
        assertEquals(urlA, vm.uiState.value.currentUrl)
        assertEquals("文章 A", vm.uiState.value.currentTitle)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun navigatingToNewPageClearsPreviousTitleBeforeRecordingHistory() = runTest {
        val fakeRecordDao = FakeReadRecordDao()
        val vm = createViewModel(recordDao = fakeRecordDao)
        val urlA = "https://www.wanandroid.com/article/100"
        val urlB = "https://developer.android.com/guide"

        vm.initialize(url = urlA, title = "文章 A", articleId = 100, collectId = -1, collected = false)
        vm.onPageFinished(urlA, "文章 A")

        vm.onAddressSubmitted(urlB)
        vm.onPageStarted(urlB)

        assertEquals(urlB, vm.uiState.value.currentUrl)
        assertEquals("", vm.uiState.value.currentTitle)
        // B 页阅读历史不得错误沿用 A 页标题
        assertEquals(urlB, fakeRecordDao.findByLink(urlB)?.title)
    }

    @Test
    fun initialServerRedirectRetainsArticleIdForCollection() = runTest {
        val api = FakeWanApi()
        val vm = createViewModel(api = api)
        val initialUrl = "http://wanandroid.com/wenda/show/14500"
        val redirectedUrl = "https://www.wanandroid.com/wenda/show/14500?from=redirect"

        vm.initialize(url = initialUrl, title = "问答", articleId = 14500, collectId = -1, collected = false)
        vm.onPageStarted(redirectedUrl)
        vm.onPageFinished(redirectedUrl, "问答详情")

        assertEquals(14500, vm.resolveIdentity(redirectedUrl).articleId)
        vm.collectCurrentPage()
        assertEquals(listOf(14500), api.collectedArticles)
        assertTrue(vm.uiState.value.collected)
    }

    @Test
    fun addressBarNavigationDuringUnfinishedInitialLoadDoesNotInheritArticleId() = runTest {
        val api = FakeWanApi()
        val vm = createViewModel(api = api)
        val urlA = "https://www.wanandroid.com/wenda/show/14500"
        val urlB = "https://example.org/other"

        // 文章 A 尚未加载完成，用户直接从地址栏跳转至网页 B
        vm.initialize(url = urlA, title = "问答 A", articleId = 14500, collectId = -1, collected = false)
        vm.onAddressSubmitted(urlB)
        vm.onPageStarted(urlB)
        assertEquals(-1, vm.resolveIdentity(urlB).articleId)

        vm.onPageFinished(urlB, "Other Page")
        assertEquals(-1, vm.resolveIdentity(urlB).articleId)
        assertEquals(urlB, vm.uiState.value.currentUrl)
    }

    @Test
    fun userLinkNavigationDuringUnfinishedInitialLoadAndLateOldFinishDoNotMixIdentity() = runTest {
        val vm = createViewModel()
        val urlA = "https://www.wanandroid.com/article/100"
        val urlB = "https://example.org/link-target"

        vm.initialize(url = urlA, title = "A", articleId = 100, collectId = -1, collected = false)
        vm.onUserNavigationRequested(NavigationSource.USER_LINK)
        vm.onPageStarted(urlB)
        // 旧页面 A 延迟触发 onPageFinished，不得覆盖当前页 B
        vm.onPageFinished(urlA, "A")
        assertEquals(urlB, vm.uiState.value.currentUrl)

        vm.onPageFinished(urlB, "B")
        assertEquals(-1, vm.resolveIdentity(urlB).articleId)
        assertEquals("B", vm.uiState.value.currentTitle)
    }

    @Test
    fun chainedInitialRedirectsRetainArticleIdUntilUserNavigatesAway() = runTest {
        val vm = createViewModel()
        val a0 = "http://wanandroid.com/a/1"
        val a1 = "https://www.wanandroid.com/a/1"
        val a2 = "https://www.wanandroid.com/a/1?step=final"
        val b = "https://developer.android.com/kotlin"

        vm.initialize(url = a0, title = "A", articleId = 88, collectId = -1, collected = false)
        vm.onPageStarted(a1)
        vm.onPageStarted(a2)
        vm.onPageFinished(a2, "A Final")
        assertEquals(88, vm.resolveIdentity(a2).articleId)

        vm.onAddressSubmitted(b)
        vm.onPageStarted(b)
        vm.onPageFinished(b, "Kotlin")
        assertEquals(-1, vm.resolveIdentity(b).articleId)
    }

    @Test
    fun readLaterWriteFailureEmitsErrorAndDoesNotFakeSuccess() = runTest {
        val failingLaterDao = FakeReadLaterDao().apply { failWrites = true }
        val vm = createViewModel(laterDao = failingLaterDao)
        vm.initialize(
            url = "https://www.wanandroid.com/article/1",
            title = "A",
            articleId = 1,
            collectId = -1,
            collected = false,
        )

        vm.toggleReadLaterCurrentPage()

        assertFalse(vm.uiState.value.readLater)
        val event = vm.uiEvents.first()
        assertTrue(event is WebUiEvent.ShowMessage)
    }

    private fun createViewModel(
        api: FakeWanApi = FakeWanApi(),
        laterDao: FakeReadLaterDao = FakeReadLaterDao(),
        recordDao: FakeReadRecordDao = FakeReadRecordDao(),
    ): WebViewModel {
        val store = ArticleCollectStore(ArticleRepository(api), FlowEventBus(), storeScope)
        val delegate = ArticleActionDelegate(
            collectStore = store,
            readLaterRepository = ReadLaterRepository { laterDao },
            readRecordRepository = ReadRecordRepository { recordDao },
        )
        return WebViewModel(delegate)
    }

    private class FakeWanApi : WanApi by unstubbedApi() {
        val collectedArticles = mutableListOf<Int>()
        override suspend fun collectArticle(articleId: Int): WanResponse<Unit> {
            collectedArticles += articleId
            return WanResponse(code = 0)
        }
    }

    private class FakeReadLaterDao : ReadLaterDao {
        private val items = MutableStateFlow<Map<String, ReadLaterModel>>(emptyMap())
        var failWrites = false

        override suspend fun insert(vararg mode: ReadLaterModel) {
            if (failWrites) throw IllegalStateException("disk full")
            items.value = items.value + mode.associateBy { it.link }
        }

        override suspend fun delete(link: String) {
            if (failWrites) throw IllegalStateException("disk full")
            items.value = items.value - link
        }

        override suspend fun deleteAll() {
            items.value = emptyMap()
        }

        override suspend fun findAll(offset: Int, count: Int) = items.value.values.toList()
        override suspend fun findLately(count: Int) = items.value.values.take(count)
        override suspend fun findByLink(link: String) = listOfNotNull(items.value[link])
        override fun observeAll(): Flow<List<ReadLaterModel>> = items.map { it.values.toList() }
        override fun observeLately(count: Int): Flow<List<ReadLaterModel>> = items.map { it.values.take(count) }
        override fun observeExists(link: String): Flow<Boolean> = items.map { it.containsKey(link) }
    }

    private class FakeReadRecordDao : ReadRecordDao {
        private val records = LinkedHashMap<String, ReadRecordModel>()

        override suspend fun insert(vararg mode: ReadRecordModel) {
            mode.forEach { records[it.link] = it }
        }

        override suspend fun updateLastTime(link: String, lastTime: Long) {
            records[link]?.let { records[link] = it.copy(lastTime = lastTime) }
        }

        override suspend fun updateTitle(link: String, title: String) {
            records[link]?.let { records[link] = it.copy(title = title) }
        }

        override suspend fun updatePercent(link: String, percent: Int, lastTime: Long) {
            records[link]?.let { existing ->
                if (existing.percent < percent) {
                    records[link] = existing.copy(percent = percent, lastTime = lastTime)
                }
            }
        }

        override suspend fun findByLink(link: String): ReadRecordModel? = records[link]
        override suspend fun delete(link: String) { records.remove(link) }
        override suspend fun deleteAll() { records.clear() }
        override suspend fun findAll(offset: Int, count: Int) = records.values.toList()
        override suspend fun findByLinks(links: List<String>) = links.mapNotNull { records[it] }
        override suspend fun deleteIfMaxCount(maxCount: Int) = Unit
        override fun observeAll(): Flow<List<ReadRecordModel>> = MutableStateFlow(records.values.toList())
        override fun observeByLink(link: String): Flow<ReadRecordModel?> = MutableStateFlow(records[link])
    }

    companion object {
        private fun unstubbedApi(): WanApi = Proxy.newProxyInstance(
            WanApi::class.java.classLoader,
            arrayOf(WanApi::class.java),
        ) { _, method, _ ->
            error("Unstubbed WanApi method: ${method.name}")
        } as WanApi
    }
}
