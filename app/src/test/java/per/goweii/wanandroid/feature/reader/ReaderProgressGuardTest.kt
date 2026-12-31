package per.goweii.wanandroid.feature.reader

import com.crayon.web.browser.WebNavigationDecision
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebNavigationRequest
import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.reader.model.ExtractionMeta
import com.crayon.web.theme.ReaderTypography
import com.crayon.web.theme.WebTheme
import com.crayon.web.theme.WebThemeColors
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.ReadLaterRepository
import per.goweii.wanandroid.data.repository.ReadRecordRepository
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.web.policy.FallbackReaderNavigationPolicy
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionAnchor
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionLoadState
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionPost
import per.goweii.wanandroid.core.web.reader.discussion.ReaderDiscussion
import per.goweii.wanandroid.core.web.reader.WanArticleStore
import per.goweii.wanandroid.core.web.reader.WanReaderHtmlRenderer
import per.goweii.wanandroid.core.web.reader.WanReaderRepository
import per.goweii.wanandroid.core.web.state.ArticleCollectStore
import per.goweii.wanandroid.core.web.state.ArticleActionDelegate
import per.goweii.wanandroid.data.local.model.ReadRecordModel
import per.goweii.wanandroid.feature.reader.delegate.ReaderDiscussionDelegate
import per.goweii.wanandroid.testing.InMemoryReadLaterDao
import per.goweii.wanandroid.testing.InMemoryReadRecordDao
import per.goweii.wanandroid.testing.unstubbedApi as createUnstubbedApi
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderProgressGuardTest {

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
    fun handledNavigationDecisionIsDistinctFromBlock() {
        val opened = mutableListOf<String>()
        val policy = WebNavigationPolicy { req ->
            opened += req.url
            WebNavigationDecision.HANDLED
        }
        val decision = policy.onNavigation(
            WebNavigationRequest(url = "https://example.com/other", isForMainFrame = true, hasGesture = true),
        )
        assertEquals(WebNavigationDecision.HANDLED, decision)
        assertEquals(listOf("https://example.com/other"), opened)
    }

    @Test
    fun incompleteDiscussionDoesNotLockReadingProgressAt100Percent() = runTest {
        val recordDao = InMemoryReadRecordDao()
        val url = "https://www.wanandroid.com/wenda/show/14500"
        recordDao.insert(ReadRecordModel(url, "问答", 1L, 1L, 0))

        val delegate = createActionDelegate(recordDao)
        // 通过 ReaderViewModel 的状态流验证：当问答回答未完整加载时，100% 进度不会被写入数据库
        val vm = createViewModelWithState(
            delegate = delegate,
            url = url,
            state = ReaderPageState.Content(
                document = sampleDocument(url),
                renderedHtml = "<html/>",
                discussion = ReaderDiscussion(answers = emptyList(), incomplete = true),
            ),
        )

        vm.onReadProgressChanged(1.0f)
        vm.flushReadProgress()

        assertEquals(0, recordDao.findByLink(url)?.percent)
        assertEquals(1.0f, vm.currentSessionProgress(), 0.001f)
    }

    @Test
    fun completeArticlePersistsScaledProgressAndTracksSessionPosition() = runTest {
        val recordDao = InMemoryReadRecordDao()
        val url = "https://www.wanandroid.com/article/200"
        recordDao.insert(ReadRecordModel(url, "文章", 1L, 1L, 0))

        var fakeNow = 2_000L
        val delegate = createActionDelegate(recordDao)
        val vm = createViewModelWithState(
            delegate = delegate,
            url = url,
            state = ReaderPageState.Content(
                document = sampleDocument(url),
                renderedHtml = "<html/>",
                discussion = null,
            ),
            clockMs = { fakeNow },
        )

        vm.onReadProgressChanged(0.6f)
        assertEquals(6000, recordDao.findByLink(url)?.percent)
        assertEquals(0.6f, vm.currentSessionProgress(), 0.001f)

        // 用户往回滚时会话内位置跟随变化（供崩溃恢复用），数据库历史最高进度保持不降
        fakeNow += 2_000L
        vm.onReadProgressChanged(0.25f)
        assertEquals(0.25f, vm.currentSessionProgress(), 0.001f)
        assertEquals(6000, recordDao.findByLink(url)?.percent)
    }

    @Test
    fun discussionProgressBlockedUntilDomAppliedConfirmed() = runTest {
        val recordDao = InMemoryReadRecordDao()
        val url = "https://www.wanandroid.com/wenda/show/14500"
        recordDao.insert(ReadRecordModel(url, "问答", 1L, 1L, 0))

        var fakeNow = 2_000L
        val delegate = createActionDelegate(recordDao)
        val vm = createViewModelWithState(
            delegate = delegate,
            url = url,
            state = ReaderPageState.Content(
                document = sampleDocument(url),
                renderedHtml = "<html/>",
                discussion = ReaderDiscussion(answers = emptyList(), incomplete = false, loadState = DiscussionLoadState.READY),
                discussionSectionHtml = "<div>answers</div>",
                discussionRevision = 1,
            ),
            clockMs = { fakeNow },
        )

        // DOM 尚未确认应用 revision=1 时，短页上报的 100% 必须被拦截
        vm.onReadProgressChanged(1.0f)
        vm.flushReadProgress()
        assertEquals(0, recordDao.findByLink(url)?.percent)

        // DOM 确认应用完成后，正常进度才允许落盘
        vm.onDiscussionDomApplied(1)
        fakeNow += 2_000L
        vm.onReadProgressChanged(0.5f)
        assertEquals(5000, recordDao.findByLink(url)?.percent)
    }

    @Test
    fun fallbackNavigationPolicyAllowsInitialRedirectButHandsOffScriptNavAfterLoad() {
        val opened = mutableListOf<String>()
        val policy = FallbackReaderNavigationPolicy(
            initialUrl = "http://wanandroid.com/blog/show/1",
            delegate = WebNavigationPolicy.HTTP_ONLY,
            onOpenExternalPage = { opened += it },
        )

        // 首次加载期间的非手势重定向放行
        assertEquals(
            WebNavigationDecision.ALLOW,
            policy.onNavigation(
                WebNavigationRequest("https://www.wanandroid.com/blog/show/1?v=2", isRedirect = true, hasGesture = false),
            ),
        )
        policy.onInitialPageFinished("https://www.wanandroid.com/blog/show/1?v=2")

        // 首次加载完成后，即使非手势脚本跳转到其他网页，也转交 WebActivity 返回 HANDLED
        assertEquals(
            WebNavigationDecision.HANDLED,
            policy.onNavigation(
                WebNavigationRequest("https://www.wanandroid.com/blog/show/999", isForMainFrame = true, hasGesture = false),
            ),
        )
        assertEquals(listOf("https://www.wanandroid.com/blog/show/999"), opened)
    }

    @Test
    fun fallbackRejectsScriptAndUnrelatedFinishBeforeInitialServerRedirect() {
        val initial = "https://example.com/article"
        val script = "https://example.com/other"
        val redirected = "https://example.com/article?canonical=1"
        val opened = mutableListOf<String>()
        val policy = FallbackReaderNavigationPolicy(initial, WebNavigationPolicy.HTTP_ONLY) { opened += it }
        assertEquals(WebNavigationDecision.HANDLED, policy.onNavigation(WebNavigationRequest(script)))
        policy.onInitialPageFinished(script)
        assertTrue(policy.isBoundDocument(initial))
        assertEquals(WebNavigationDecision.ALLOW, policy.onNavigation(WebNavigationRequest(redirected, isRedirect = true)))
        policy.onInitialPageFinished(redirected)
        assertEquals(WebNavigationDecision.HANDLED, policy.onNavigation(WebNavigationRequest(script, isRedirect = true)))
        assertTrue(policy.isBoundDocument(redirected))
        assertEquals(listOf(script, script), opened)
    }

    @Test
    fun articleStoreSessionNamespaceRotationIsolatesOldWritesAndPreservesNewSessionCache() = runTest {
        val tempDir: File = withContext(Dispatchers.IO) {
            Files.createTempDirectory("wan-article-store-test")
        }.toFile()
        try {
            val store = WanArticleStore(tempDir)
            val url = "https://www.wanandroid.com/article/10"
            val oldNamespace = store.currentNamespace()

            // 旧会话写入文章
            store.save(url, sampleDocument(url).copy(title = "Old Session"), namespace = oldNamespace)
            assertEquals("Old Session", store.load(url)?.title)

            // 退出登录切换会话命名空间，新会话立即可见为空
            val newNamespace = store.rotateNamespace()
            assertEquals(null, store.load(url))

            // 模拟旧会话在途请求延迟落盘到旧命名空间 + 新会话同时写入新文章
            store.save(url, sampleDocument(url).copy(title = "Stale Late Write"), namespace = oldNamespace)
            store.save(url, sampleDocument(url).copy(title = "New Session"), namespace = newNamespace)

            // 后台清理非活跃命名空间后，新会话缓存必须完好保留，旧会话不可见
            store.cleanupStaleNamespaces()
            assertEquals("New Session", store.load(url)?.title)
            assertEquals(null, store.load(url, namespace = oldNamespace))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun discussionDelegateQueuesExistingPatchAfterActivityRecreation() {
        val loadedHtmls = mutableListOf<String>()
        val delegate = ReaderDiscussionDelegate(
            onRetryAnswers = {},
            onAnswerAnchor = { _, _ -> },
            onDiscussionDomApplied = {},
        )
        val recreatedState = ReaderPageState.Content(
            document = sampleDocument("https://www.wanandroid.com/wenda/show/14500"),
            renderedHtml = "<html>question-loading</html>",
            discussion = ReaderDiscussion(answers = emptyList(), incomplete = false, loadState = DiscussionLoadState.READY),
            discussionSectionHtml = "<section>real answers</section>",
            discussionRevision = 1,
        )

        delegate.onContentState(recreatedState, webView = null) { loadedHtmls += it }

        assertEquals(listOf("<html>question-loading</html>"), loadedHtmls)
        val patchField = ReaderDiscussionDelegate::class.java.getDeclaredField("pendingPatch")
        patchField.isAccessible = true
        assertTrue(patchField.get(delegate) != null)
    }

    @Test
    fun switchToBrowserFallbackClearsDocumentAndResolvesFallbackTitleAndError() = runTest {
        val recordDao = InMemoryReadRecordDao()
        val url = "https://www.wanandroid.com/article/300"
        recordDao.insert(ReadRecordModel(url, "", 1L, 1L, 0))

        val vm = createViewModelWithState(
            delegate = createActionDelegate(recordDao),
            url = url,
            state = ReaderPageState.Content(
                document = sampleDocument(url),
                renderedHtml = "<html/>",
                discussion = null,
            ),
            initialTitle = "",
        )
        assertTrue(vm.uiState.value.activeDocument != null)

        // 正文转原网页：清空 activeDocument 并切至 BrowserFallback
        vm.switchToBrowserFallback(reason = "render error", allowArticleRecovery = false)
        val fallback = vm.uiState.value.pageState as ReaderPageState.BrowserFallback
        assertEquals(url, fallback.url)
        assertEquals("render error", fallback.reason)
        assertEquals(null, vm.uiState.value.activeDocument)

        // 原网页解析到标题后回写标题与阅读历史
        vm.onFallbackTitleResolved("原网页标题")
        assertEquals("原网页标题", vm.uiState.value.title)
        assertEquals("原网页标题", recordDao.findByLink(url)?.title)

        // 原网页 404 时进入 Error 态
        vm.showPageError(message = "Not Found", httpStatusCode = 404, url = url)
        val error = vm.uiState.value.pageState as ReaderPageState.Error
        assertEquals(404, error.httpStatusCode)
        assertEquals(url, error.url)
    }

    @Test
    fun flushReadProgressOnExitPersistsThrottledProgressImmediately() = runTest {
        val recordDao = InMemoryReadRecordDao()
        val url = "https://www.wanandroid.com/article/301"
        recordDao.insert(ReadRecordModel(url, "长文", 1L, 1L, 0))

        var fakeNow = 2_000L
        val vm = createViewModelWithState(
            delegate = createActionDelegate(recordDao),
            url = url,
            state = ReaderPageState.Content(
                document = sampleDocument(url),
                renderedHtml = "<html/>",
                discussion = null,
            ),
            clockMs = { fakeNow },
        )

        // 首次达到节流门槛立即落盘 30%
        vm.onReadProgressChanged(0.30f)
        assertEquals(3000, recordDao.findByLink(url)?.percent)

        // 100ms 后滚动到 34%（未满时间间隔与最小增量，被节流暂存）
        fakeNow += 100L
        vm.onReadProgressChanged(0.34f)
        assertEquals(3000, recordDao.findByLink(url)?.percent)

        // 页面 onPause / onDestroy 退出前调用 flushReadProgress 必须立即落盘
        vm.flushReadProgress()
        assertEquals(3400, recordDao.findByLink(url)?.percent)
    }

    @Test
    fun flushReadProgressSurvivesViewModelScopeCancellation() = runTest {
        val url = "https://www.wanandroid.com/article/302"
        val enteredFlush = CompletableDeferred<Unit>()
        val releaseFlush = CompletableDeferred<Unit>()
        val recordDao = object : InMemoryReadRecordDao() {
            override suspend fun updatePercent(link: String, percent: Int, lastTime: Long) {
                if (percent == 3400) {
                    enteredFlush.complete(Unit)
                    releaseFlush.await()
                }
                super.updatePercent(link, percent, lastTime)
            }
        }
        recordDao.insert(ReadRecordModel(url, "长文", 1L, 1L, 0))

        var fakeNow = 2_000L
        val vm = createViewModelWithState(
            delegate = createActionDelegate(recordDao),
            url = url,
            state = ReaderPageState.Content(
                document = sampleDocument(url),
                renderedHtml = "<html/>",
                discussion = null,
            ),
            clockMs = { fakeNow },
        )

        vm.onReadProgressChanged(0.30f)
        assertEquals(3000, recordDao.findByLink(url)?.percent)
        fakeNow += 100L
        vm.onReadProgressChanged(0.34f)
        assertEquals(3000, recordDao.findByLink(url)?.percent)

        // 退出前 flush 进入 Room 写入的挂起点；随后 onDestroy 会 clear ViewModelStore 并取消 viewModelScope。
        vm.flushReadProgress()
        assertTrue(enteredFlush.isCompleted)
        vm.viewModelScope.cancel()
        releaseFlush.complete(Unit)

        assertEquals(3400, recordDao.findByLink(url)?.percent)
    }

    @Test
    fun loadArticleReRendersHtmlWhenThemeChangesAfterRecreateAndPreservesProgress() = runTest {
        val recordDao = InMemoryReadRecordDao()
        val url = "https://www.wanandroid.com/article/401"
        val renderer = WanReaderHtmlRenderer("https://appassets.androidplatform.net/assets/reader/")
        val lightTheme = WebTheme(
            isDark = false,
            colors = WebThemeColors(
                surface = 0xFFFFFFFF.toInt(),
                onSurface = 0xFF111111.toInt(),
                surfaceContainerLow = 0xFFF7F8FA.toInt(),
                surfaceContainer = 0xFFF3F4F6.toInt(),
                onSurfaceVariant = 0xFF555555.toInt(),
                primary = 0xFF1A73E8.toInt(),
                onPrimary = 0xFFFFFFFF.toInt(),
                primaryContainer = 0xFFD2E3FC.toInt(),
                onPrimaryContainer = 0xFF041E49.toInt(),
                outlineVariant = 0xFFDADCE0.toInt(),
            ),
        )
        val darkTheme = WebTheme(
            isDark = true,
            colors = WebThemeColors(
                surface = 0xFF121316.toInt(),
                onSurface = 0xFFE6E8EE.toInt(),
                surfaceContainerLow = 0xFF181A1F.toInt(),
                surfaceContainer = 0xFF1E2025.toInt(),
                onSurfaceVariant = 0xFFAAB0BC.toInt(),
                primary = 0xFFA8C7FA.toInt(),
                onPrimary = 0xFF062E6F.toInt(),
                primaryContainer = 0xFF0842A0.toInt(),
                onPrimaryContainer = 0xFFD3E3FD.toInt(),
                outlineVariant = 0xFF44474E.toInt(),
            ),
        )
        val typography = ReaderTypography.from(readerFontSizeSp = 16, systemFontScale = 1f)
        val doc = sampleDocument(url)
        val initialLightHtml = renderer.render(doc, lightTheme, typography)

        val vm = createViewModelWithState(
            delegate = createActionDelegate(recordDao),
            url = url,
            state = ReaderPageState.Content(
                document = doc,
                renderedHtml = initialLightHtml,
                restoreProgress = 0f,
                discussion = null,
            ),
        )
        vm.onReadProgressChanged(0.55f)

        // 模拟换肤/切夜间模式 recreate() 后 loadData() 以新主题再次调用 loadArticle
        vm.loadArticle(renderer = renderer, theme = darkTheme, typography = typography)

        // 等待 Dispatchers.Default 重渲染完成后校验状态更新
        val deadline = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < deadline) {
            val content = vm.uiState.value.pageState as? ReaderPageState.Content
            if (content != null && content.renderedHtml != initialLightHtml) break
            withContext(Dispatchers.IO) {
                Thread.sleep(10L)
            }
        }

        val updated = vm.uiState.value.pageState as ReaderPageState.Content
        assertTrue(updated.renderedHtml != initialLightHtml)
        assertTrue(updated.renderedHtml.contains("#121316", ignoreCase = true))
        assertEquals(0.55f, updated.restoreProgress, 0.001f)
    }

    @Test
    fun resolveRestoreProgressAndAnchorPreferLatestSessionOverInitialStateOnRecreate() = runTest {
        val recordDao = InMemoryReadRecordDao()
        val url = "https://www.wanandroid.com/wenda/show/14501"
        val initialAnchor = DiscussionAnchor(answerId = 100, offsetPx = 12)
        val initialState = ReaderPageState.Content(
            document = sampleDocument(url),
            renderedHtml = "<html>wenda</html>",
            restoreProgress = 0.25f,
            discussion = ReaderDiscussion(
                answers = listOf(
                    DiscussionPost(id = 100, author = "A", date = "2026", likes = 1, contentHtml = "<p>a</p>", preview = "a"),
                    DiscussionPost(id = 205, author = "B", date = "2026", likes = 2, contentHtml = "<p>b</p>", preview = "b"),
                ),
                incomplete = false,
                loadState = DiscussionLoadState.READY,
            ),
            restoreAnchor = initialAnchor,
        )
        val vm = createViewModelWithState(
            delegate = createActionDelegate(recordDao),
            url = url,
            state = initialState,
        )

        // 未滚动前，重建恢复沿用初始加载的历史进度与锚点
        assertEquals(0.25f, vm.resolveRestoreProgress(initialState), 0.001f)
        assertEquals(initialAnchor, vm.resolveRestoreAnchor(initialState))

        // 滚动并阅读到新的回答后，即使 renderedHtml 不变，重建恢复也应返回最新会话进度与锚点
        vm.onReadProgressChanged(0.72f)
        vm.onDiscussionAnchorChanged(answerId = 205, offsetPx = 48)
        assertEquals(0.72f, vm.resolveRestoreProgress(initialState), 0.001f)
        assertEquals(DiscussionAnchor(answerId = 205, offsetPx = 48), vm.resolveRestoreAnchor(initialState))

        // 用户主动滚回顶部（0f）时，应恢复 0f 而不是回退到历史 0.25f
        vm.onReadProgressChanged(0f)
        assertEquals(0f, vm.resolveRestoreProgress(initialState), 0.001f)
    }

    @Test
    fun shortQuestionPlaceholderDoesNotAllowShortPageCompletionUntilDiscussionApplied() = runTest {
        val url = "https://www.wanandroid.com/wenda/show/14600"
        val loading = ReaderPageState.Content(
            document = sampleDocument(url),
            renderedHtml = "<html/>",
            discussion = ReaderDiscussion(
                answers = emptyList(),
                incomplete = true,
                loadState = DiscussionLoadState.LOADING,
            ),
        )
        val loadingVm = createViewModelWithState(
            delegate = createActionDelegate(InMemoryReadRecordDao()),
            url = url,
            state = loading,
        )
        assertEquals(false, loadingVm.canAllowShortPageProgress())

        val ready = loading.copy(
            discussion = ReaderDiscussion(
                answers = emptyList(),
                incomplete = false,
                loadState = DiscussionLoadState.READY,
            ),
            discussionRevision = 1,
        )
        val readyVm = createViewModelWithState(
            delegate = createActionDelegate(InMemoryReadRecordDao()),
            url = url,
            state = ready,
        )
        assertEquals(false, readyVm.canAllowShortPageProgress()) // DOM 尚未确认该 revision
        readyVm.onDiscussionDomApplied(1)
        assertEquals(true, readyVm.canAllowShortPageProgress())
    }

    @Test
    fun nullableSessionProgressPreservesExplicitScrollToTop() = runTest {
        val url = "https://www.wanandroid.com/article/303"
        val vm = createViewModelWithState(
            delegate = createActionDelegate(InMemoryReadRecordDao()),
            url = url,
            state = ReaderPageState.Content(
                document = sampleDocument(url),
                renderedHtml = "<html/>",
                discussion = null,
            ),
        )
        assertEquals(null, vm.currentSessionProgressOrNull())
        vm.onReadProgressChanged(0f)
        assertEquals(0f, vm.currentSessionProgressOrNull() ?: -1f, 0.001f)
    }

    @Test
    fun scrollingBackToQuestionTopClearsSessionAnchorAndRestoreFallback() = runTest {
        val url = "https://www.wanandroid.com/wenda/show/14601"
        val state = ReaderPageState.Content(
            document = sampleDocument(url),
            renderedHtml = "<html/>",
            discussion = ReaderDiscussion(
                answers = listOf(
                    DiscussionPost(
                        id = 100, author = "A", date = "2026", likes = 1,
                        contentHtml = "<p>a</p>", preview = "a",
                    ),
                    DiscussionPost(
                        id = 205, author = "B", date = "2026", likes = 2,
                        contentHtml = "<p>b</p>", preview = "b",
                    ),
                ),
                incomplete = false,
                loadState = DiscussionLoadState.READY,
            ),
            restoreAnchor = DiscussionAnchor(answerId = 100, offsetPx = 12),
        )
        val vm = createViewModelWithState(
            delegate = createActionDelegate(InMemoryReadRecordDao()),
            url = url,
            state = state,
        )
        vm.onDiscussionAnchorChanged(205, 48)
        assertEquals(205, vm.currentDiscussionAnchor()?.answerId)

        vm.onDiscussionAnchorChanged(0, 0)

        assertEquals(null, vm.currentDiscussionAnchor())
        val content = vm.uiState.value.pageState as ReaderPageState.Content
        assertEquals(null, content.restoreAnchor)
        assertEquals(null, vm.resolveRestoreAnchor(content))
    }

    private fun createActionDelegate(recordDao: InMemoryReadRecordDao): ArticleActionDelegate {
        val store = ArticleCollectStore(ArticleRepository(unstubbedApi()), FlowEventBus(), storeScope)
        return ArticleActionDelegate(
            collectStore = store,
            readLaterRepository = ReadLaterRepository { EmptyReadLaterDao },
            readRecordRepository = ReadRecordRepository { recordDao },
        )
    }

    private fun createViewModelWithState(
        delegate: ArticleActionDelegate,
        url: String,
        state: ReaderPageState,
        clockMs: () -> Long = { 2_000L },
        initialTitle: String = "标题",
    ): ReaderViewModel {
        // 仅测进度守卫，使用反射设置已加载的 pageState，避免触发 Android Context / 磁盘缓存依赖
        val dummyRepo = unsafeAllocate<WanReaderRepository>()
        val vm = ReaderViewModel(dummyRepo, delegate, anchorStore = null, clockMs = clockMs)
        vm.initialize(url = url, title = initialTitle, articleId = 1, collectId = -1, collected = false)
        val field = ReaderViewModel::class.java.getDeclaredField("_uiState")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val stateFlow = field.get(vm) as MutableStateFlow<ReaderUiState>
        stateFlow.value = stateFlow.value.copy(pageState = state)
        assertTrue(vm.uiState.value.pageState is ReaderPageState.Content)
        return vm
    }

    private fun sampleDocument(url: String) = ArticleDocument(
        id = "doc",
        sourceUrl = url,
        finalUrl = url,
        siteId = null,
        title = "测试文章",
        byline = null,
        publishedAt = null,
        contentHtml = "<p>hello</p>",
        plainText = "hello",
        headings = emptyList(),
        meta = ExtractionMeta("test", 1, 1, 1, 0L, "hash"),
    )

    @Suppress("UNCHECKED_CAST")
    private inline fun <reified T> unsafeAllocate(): T {
        val unsafeClass = Class.forName("sun.misc.Unsafe")
        val f = unsafeClass.getDeclaredField("theUnsafe")
        f.isAccessible = true
        val unsafe = f.get(null)
        val allocate = unsafeClass.getMethod("allocateInstance", Class::class.java)
        return allocate.invoke(unsafe, T::class.java) as T
    }

    private val EmptyReadLaterDao = InMemoryReadLaterDao()

    companion object {
        private fun unstubbedApi(): WanApi = createUnstubbedApi()
    }
}
