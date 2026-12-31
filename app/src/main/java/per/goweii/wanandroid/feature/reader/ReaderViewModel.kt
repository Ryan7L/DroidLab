package per.goweii.wanandroid.feature.reader

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.theme.ReaderTypography
import com.crayon.web.theme.WebTheme
import com.crayon.web.util.ContentUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.isActive
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionAnchor
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionLoadState
import per.goweii.wanandroid.core.web.reader.discussion.ReaderDiscussion
import per.goweii.wanandroid.core.web.reader.ReaderLoadResult
import per.goweii.wanandroid.core.web.reader.discussion.WanDiscussionAnchorStore
import per.goweii.wanandroid.core.web.reader.WanReaderHtmlRenderer
import per.goweii.wanandroid.core.web.reader.WanReaderRepository
import per.goweii.wanandroid.core.web.reader.site.JuejinPageRecovery
import per.goweii.wanandroid.core.web.reader.site.WanQuestionSiteExtractor
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.web.state.ArticleActionDelegate
import kotlin.math.abs

/**
 * 阅读页 ViewModel：
 * - 管理 `ReaderUiState` 互斥状态机与后台 HTML 渲染（`Dispatchers.Default`）；
 * - 问答页支持渐进式先显题干、原地刷新回答区域与局部重试，并优先按回答 ID 恢复阅读位置；
 * - 订阅共享收藏状态与 Room 稍后读 `Flow`，节流持久化阅读进度。
 */
class ReaderViewModel(
    private val readerRepository: WanReaderRepository,
    private val articleActions: ArticleActionDelegate,
    private val anchorStore: WanDiscussionAnchorStore? = null,
    private val clockMs: () -> Long = SystemClock::elapsedRealtime,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<ReaderUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<ReaderUiEvent> = _uiEvents.receiveAsFlow()

    private var boundUrl: String = ""
    private var boundArticleId: Int = -1
    private var boundCollectId: Int = -1
    private var initialized: Boolean = false

    private var loadJob: Job? = null
    private var reRenderJob: Job? = null
    private var retryDiscussionJob: Job? = null
    private var renderedTheme: WebTheme? = null
    private var renderedTypography: ReaderTypography? = null
    private var lastSavedProgress: Float = 0f
    private var lastProgressSaveAtMs: Long = 0L
    private var pendingProgress: Float = 0f
    private var latestSessionProgress: Float? = null
    private var latestSessionAnchor: DiscussionAnchor? = null
    private var boundQuestionId: Int? = null
    private var appliedDiscussionRevision: Int = -1
    private val anchorWriteMutex = Mutex()

    /** 初始化文章身份并建立收藏/稍后读状态订阅（同实例仅初始化一次）。 */
    fun initialize(
        url: String,
        title: String,
        articleId: Int,
        collectId: Int,
        collected: Boolean,
    ) {
        if (initialized) return
        initialized = true

        boundUrl = url.trim()
        boundArticleId = articleId
        boundCollectId = collectId
        boundQuestionId = WanQuestionSiteExtractor.questionId(boundUrl)

        _uiState.update {
            it.copy(
                title = title.trim(),
                collected = collected,
            )
        }
        articleActions.seedCollect(
            articleId = boundArticleId,
            collectId = boundCollectId,
            url = boundUrl,
            collected = collected,
        )

        viewModelScope.launch {
            articleActions.observeCollected(
                articleId = boundArticleId,
                url = boundUrl,
                initialCollected = collected,
            ).collect { isCollected ->
                _uiState.update { it.copy(collected = isCollected) }
            }
        }
        viewModelScope.launch {
            articleActions.observeReadLater(MutableStateFlow(boundUrl)).collect { isReadLater ->
                _uiState.update { it.copy(readLater = isReadLater) }
            }
        }
    }

    /** 渐进式加载阅读正文并在后台线程渲染 HTML；提取失败时切换到 [ReaderPageState.BrowserFallback]。 */
    fun loadArticle(
        renderer: WanReaderHtmlRenderer,
        theme: WebTheme,
        typography: ReaderTypography,
        forceRefresh: Boolean = false,
    ) {
        val url = boundUrl
        if (url.isBlank() || !ContentUtils.isHttpOrHttps(url)) {
            _uiState.update {
                it.copy(pageState = ReaderPageState.Error("只支持 http/https 文章地址", url = url))
            }
            _uiEvents.trySend(ReaderUiEvent.ShowMessageRes(R.string.reader_invalid_url))
            return
        }

        // 若已加载完成且非强制刷新：主题或排版变更时基于已有文档就地重渲染 HTML，否则直接复用已有状态。
        if (!forceRefresh && _uiState.value.pageState !is ReaderPageState.Loading) {
            val content = _uiState.value.pageState as? ReaderPageState.Content
            if (content != null && (theme != renderedTheme || typography != renderedTypography)) {
                reRenderCurrentContent(
                    content = content,
                    renderer = renderer,
                    theme = theme,
                    typography = typography,
                )
            }
            return
        }

        loadJob?.cancel()
        reRenderJob?.cancel()
        retryDiscussionJob?.cancel()
        renderedTheme = null
        renderedTypography = null
        if (forceRefresh) {
            latestSessionProgress = null
            latestSessionAnchor = null
        }
        _uiState.update { it.copy(pageState = ReaderPageState.Loading) }

        loadJob = viewModelScope.launch {
            val savedProgress = articleActions.findReadProgress(url)
            lastSavedProgress = savedProgress
            articleActions.recordReadHistory(url, _uiState.value.title)

            try {
                readerRepository.loadProgressive(url, forceRefresh = forceRefresh).collect { result ->
                    when (result) {
                        is ReaderLoadResult.Success -> {
                            handleLoadSuccess(
                                result = result,
                                url = url,
                                savedProgress = savedProgress,
                                renderer = renderer,
                                theme = theme,
                                typography = typography,
                            )
                        }

                        is ReaderLoadResult.Failure -> {
                            val status = result.httpStatusCode
                            if (status == HTTP_NOT_FOUND || status == HTTP_GONE) {
                                showPageError(
                                    message = result.message,
                                    httpStatusCode = status,
                                    url = url,
                                )
                            } else {
                                switchToBrowserFallback(result.message, allowArticleRecovery = true)
                            }
                        }
                    }
                }
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (exception: Exception) {
                switchToBrowserFallback(exception.message.orEmpty())
            }
        }
    }

    private suspend fun handleLoadSuccess(
        result: ReaderLoadResult.Success,
        url: String,
        savedProgress: Float,
        renderer: WanReaderHtmlRenderer,
        theme: WebTheme,
        typography: ReaderTypography,
    ) {
        val doc = result.document
        val questionId = WanQuestionSiteExtractor.questionId(doc.finalUrl)
        if (questionId != null) {
            boundQuestionId = questionId
        }
        val docTitle = doc.title.takeIf { it.isNotBlank() }
        if (docTitle != null) {
            if (_uiState.value.title.isBlank()) {
                _uiState.update { it.copy(title = docTitle) }
            }
            articleActions.updateReadHistoryTitle(url, docTitle)
        }

        val savedAnchor = questionId?.let { id ->
            withContext(Dispatchers.IO) { anchorStore?.load(id) }
        }
        val existingContent = _uiState.value.pageState as? ReaderPageState.Content
        // 若题干已渲染且本次仅是渐进式回答更新，则只生成回答区片段供原地 DOM 替换，保留当前滚动位置。
        if (existingContent != null && existingContent.document.id == doc.id && result.discussion != null) {
            val sectionHtml = withContext(Dispatchers.Default) {
                renderer.renderDiscussionSection(doc, result.discussion)
            }
            _uiState.update { state ->
                // 重渲染可能在本段挂起期间替换 renderedHtml/主题；必须基于最新 Content 更新，不能回写旧快照。
                val current = state.pageState as? ReaderPageState.Content
                if (current == null || current.document.id != doc.id) return@update state
                state.copy(
                    pageState = current.copy(
                        discussion = result.discussion,
                        discussionSectionHtml = sectionHtml,
                        discussionRevision = current.discussionRevision + 1,
                        restoreAnchor = savedAnchor?.takeIf { result.discussion.answers.isNotEmpty() },
                    ),
                )
            }
            return
        }

        val renderedHtml = withContext(Dispatchers.Default) {
            renderer.render(doc, theme, typography, result.discussion)
        }
        renderedTheme = theme
        renderedTypography = typography
        val hasAnswerAnchor = savedAnchor != null && !result.discussion?.answers.isNullOrEmpty()
        // 即使存在回答锚点，仍保留历史百分比作为原回答被删除时的降级恢复值。
        val restoreProgress = if (result.discussion?.loadState == DiscussionLoadState.LOADING) {
            savedProgress.takeIf { it in MIN_RESTORE_PROGRESS..MAX_RESTORE_PROGRESS } ?: 0f
        } else {
            savedProgress.takeIf { it in MIN_RESTORE_PROGRESS..MAX_RESTORE_PROGRESS } ?: 0f
        }
        appliedDiscussionRevision = -1
        _uiState.update {
            it.copy(
                pageState = ReaderPageState.Content(
                    document = doc,
                    renderedHtml = renderedHtml,
                    restoreProgress = restoreProgress,
                    discussion = result.discussion,
                    discussionSectionHtml = null,
                    discussionRevision = 0,
                    restoreAnchor = savedAnchor.takeIf { hasAnswerAnchor },
                ),
            )
        }
    }

    /** 换肤、日夜模式切换或排版变更后，无需重新抓取网络/磁盘缓存，直接用新主题与排版重渲染当前文档。 */
    private fun reRenderCurrentContent(
        content: ReaderPageState.Content,
        renderer: WanReaderHtmlRenderer,
        theme: WebTheme,
        typography: ReaderTypography,
    ) {
        reRenderJob?.cancel()
        reRenderJob = viewModelScope.launch {
            while (isActive) {
                val latestContent = _uiState.value.pageState as? ReaderPageState.Content ?: return@launch
                if (latestContent.document.id != content.document.id) return@launch
                val sourceRevision = latestContent.discussionRevision
                val html = withContext(Dispatchers.Default) {
                    renderer.render(latestContent.document, theme, typography, latestContent.discussion)
                }
                val current = _uiState.value.pageState as? ReaderPageState.Content ?: return@launch
                if (current.document.id != content.document.id) return@launch
                // 渲染期间讨论答案可能更新：用最新的 discussion/章节版本重新渲染，避免把旧占位写回。
                if (current.discussionRevision != sourceRevision) continue
                renderedTheme = theme
                renderedTypography = typography
                appliedDiscussionRevision = -1
                val effectiveProgress = resolveRestoreProgress(current)
                val effectiveAnchor = resolveRestoreAnchor(current)
                _uiState.update { state ->
                    val cur = state.pageState as? ReaderPageState.Content ?: return@update state
                    if (cur.document.id != content.document.id) return@update state
                    state.copy(
                        pageState = cur.copy(
                            renderedHtml = html,
                            restoreProgress = effectiveProgress,
                            discussionSectionHtml = null,
                            restoreAnchor = effectiveAnchor,
                        ),
                    )
                }
                return@launch
            }
        }
    }

    /** 回答加载失败后的局部重试：不重刷题干，仅原地更新回答区 DOM。 */
    fun retryDiscussion(renderer: WanReaderHtmlRenderer) {
        val content = _uiState.value.pageState as? ReaderPageState.Content ?: return
        val questionId = boundQuestionId ?: WanQuestionSiteExtractor.questionId(content.document.finalUrl) ?: return
        if (retryDiscussionJob?.isActive == true) return

        retryDiscussionJob = viewModelScope.launch {
            val loadingDiscussion = ReaderDiscussion(
                answers = emptyList(),
                incomplete = true,
                loadState = DiscussionLoadState.LOADING,
            )
            val loadingSection = withContext(Dispatchers.Default) {
                renderer.renderDiscussionSection(content.document, loadingDiscussion)
            }
            _uiState.update { state ->
                val cur = state.pageState as? ReaderPageState.Content ?: return@update state
                state.copy(
                    pageState = cur.copy(
                        discussion = loadingDiscussion,
                        discussionSectionHtml = loadingSection,
                        discussionRevision = cur.discussionRevision + 1,
                        restoreAnchor = null,
                    ),
                )
            }

            val updatedDiscussion = try {
                readerRepository.loadDiscussion(questionId, content.document.finalUrl)
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (_: Exception) {
                ReaderDiscussion(incomplete = true, loadState = DiscussionLoadState.FAILED)
            }

            val savedAnchor = withContext(Dispatchers.IO) { anchorStore?.load(questionId) }
            val updatedSection = withContext(Dispatchers.Default) {
                renderer.renderDiscussionSection(content.document, updatedDiscussion)
            }
            _uiState.update { state ->
                val cur = state.pageState as? ReaderPageState.Content ?: return@update state
                state.copy(
                    pageState = cur.copy(
                        discussion = updatedDiscussion,
                        discussionSectionHtml = updatedSection,
                        discussionRevision = cur.discussionRevision + 1,
                        restoreAnchor = savedAnchor?.takeIf { updatedDiscussion.answers.isNotEmpty() },
                    ),
                )
            }
        }
    }

    /** 将当前阅读页切换为降级原网页状态（同时清空旧 document 防止状态串用）。 */
    fun switchToBrowserFallback(reason: String = "", allowArticleRecovery: Boolean = false) {
        if (boundUrl.isBlank()) return
        _uiState.update {
            it.copy(
                pageState = ReaderPageState.BrowserFallback(
                    url = boundUrl,
                    reason = reason,
                    allowArticleRecovery = allowArticleRecovery,
                ),
            )
        }
    }

    /** 已加载的网页只作为正文来源，仍由本地阅读模板展示；渲染失败降级时不重复恢复。 */
    internal suspend fun restoreJuejinArticle(
        fallback: ReaderPageState.BrowserFallback,
        article: ArticleDocument,
        renderer: WanReaderHtmlRenderer,
        theme: WebTheme,
        typography: ReaderTypography,
    ) {
        if (!fallback.allowArticleRecovery || _uiState.value.pageState !== fallback ||
            !JuejinPageRecovery.samePost(boundUrl, article.finalUrl)
        ) return
        val html = withContext(Dispatchers.Default) { renderer.render(article, theme, typography) }
        if (_uiState.value.pageState !== fallback) return
        renderedTheme = theme
        renderedTypography = typography
        _uiState.update { state ->
            state.copy(
                title = article.title.ifBlank { state.title },
                pageState = ReaderPageState.Content(
                    document = article,
                    renderedHtml = html,
                    restoreProgress = lastSavedProgress.takeIf { it in MIN_RESTORE_PROGRESS..MAX_RESTORE_PROGRESS } ?: 0f,
                ),
            )
        }
        viewModelScope.launch {
            if (article.title.isNotBlank()) {
                articleActions.updateReadHistoryTitle(boundUrl, article.title)
            }
            readerRepository.cacheRecoveredDocument(boundUrl, article)
        }
    }

    /** 降级页仅在确认属于当前绑定文章时更新标题与历史记录。 */
    fun onFallbackTitleResolved(resolvedTitle: String) {
        val cleanTitle = resolvedTitle.trim()
        if (cleanTitle.isEmpty()) return
        if (_uiState.value.title.isBlank()) {
            _uiState.update { it.copy(title = cleanTitle) }
        }
        viewModelScope.launch {
            articleActions.updateReadHistoryTitle(boundUrl, cleanTitle)
        }
    }

    /** 确认 WebView DOM 已成功应用 [revision] 版本的回答区，之后才允许持久化问答阅读进度。 */
    fun onDiscussionDomApplied(revision: Int) {
        if (revision > appliedDiscussionRevision) {
            appliedDiscussionRevision = revision
        }
    }

    /** 记录问答正在阅读的回答 ID 与偏移（按锁串行落盘，防止异步写入乱序覆盖最新位置）。 */
    fun onDiscussionAnchorChanged(answerId: Int, offsetPx: Int) {
        if (answerId <= 0) {
            // 用户滚回题干顶部：清空会话锚点及已持久化记录，避免恢复时被拉回旧回答。
            latestSessionAnchor = null
            _uiState.update { state ->
                val content = state.pageState as? ReaderPageState.Content ?: return@update state
                if (content.restoreAnchor == null) state
                else state.copy(pageState = content.copy(restoreAnchor = null))
            }
            val questionId = boundQuestionId ?: return
            val store = anchorStore ?: return
            viewModelScope.launch(Dispatchers.IO) {
                anchorWriteMutex.withLock { store.clear(questionId) }
            }
            return
        }
        val anchor = DiscussionAnchor(answerId = answerId, offsetPx = offsetPx.coerceAtLeast(0))
        latestSessionAnchor = anchor
        val questionId = boundQuestionId ?: return
        val store = anchorStore ?: return
        viewModelScope.launch(Dispatchers.IO) {
            anchorWriteMutex.withLock {
                val latest = latestSessionAnchor ?: anchor
                store.save(questionId, latest)
            }
        }
    }

    /** 返回当前会话内最新阅读的回答锚点（供渲染进程崩溃重建后恢复）。 */
    fun currentDiscussionAnchor(): DiscussionAnchor? = latestSessionAnchor

    /** 问答仍在加载占位阶段时，不允许页面完成回调把短页误报为 100% 会话进度。 */
    fun canAllowShortPageProgress(): Boolean {
        val content = _uiState.value.pageState as? ReaderPageState.Content ?: return false
        val discussion = content.discussion ?: return true
        if (discussion.incomplete || discussion.loadState != DiscussionLoadState.READY) return false
        return appliedDiscussionRevision >= content.discussionRevision
    }

    /** 解析重建/恢复时应采用的阅读进度：优先取当前会话已上报位置（含主动滑回顶部 0f），未滚动过再回退历史进度。 */
    fun resolveRestoreProgress(content: ReaderPageState.Content): Float =
        latestSessionProgress ?: content.restoreProgress

    /** 解析重建/恢复时应采用的问答回答锚点：优先取当前会话最新锚点，否则回退初始加载锚点。 */
    fun resolveRestoreAnchor(content: ReaderPageState.Content): DiscussionAnchor? {
        if (content.discussion?.answers.isNullOrEmpty()) return null
        return latestSessionAnchor ?: content.restoreAnchor
    }

    /** 接收阅读器 JS 上报的滚动进度，按增量和节流窗口落盘；问答 DOM 未就绪或回答不完整时禁止落盘。 */
    fun onReadProgressChanged(percent: Float) {
        val content = _uiState.value.pageState as? ReaderPageState.Content ?: return
        val clamped = percent.coerceIn(0f, 1f)
        latestSessionProgress = clamped
        if (!canPersistProgress(content)) return
        pendingProgress = maxOf(pendingProgress, clamped)
        val now = clockMs()
        val delta = abs(clamped - lastSavedProgress)
        val shouldPersist = clamped > lastSavedProgress && (
            clamped >= 0.99f ||
                (delta >= PROGRESS_MIN_DELTA && now - lastProgressSaveAtMs >= PROGRESS_THROTTLE_MS)
            )
        if (shouldPersist) {
            persistProgress(clamped, now)
        }
    }

    /** 返回当前会话内的最新阅读进度（供渲染进程崩溃重建后恢复原滚动位置）。 */
    fun currentSessionProgress(): Float = latestSessionProgress ?: 0f

    /** 可空版本：区分“未滚动”与用户主动滚回顶部（0f），供渲染进程恢复使用。 */
    fun currentSessionProgressOrNull(): Float? = latestSessionProgress

    /** 页面暂停/退出前立即刷入尚未落盘的最新阅读进度。 */
    fun flushReadProgress() {
        val content = _uiState.value.pageState as? ReaderPageState.Content ?: return
        if (!canPersistProgress(content)) return
        if (pendingProgress > lastSavedProgress) {
            persistProgress(pendingProgress, clockMs(), surviveCancellation = true)
        }
    }

    private fun canPersistProgress(content: ReaderPageState.Content): Boolean {
        val discussion = content.discussion ?: return true
        if (discussion.incomplete || discussion.loadState != DiscussionLoadState.READY) {
            return false
        }
        return appliedDiscussionRevision >= content.discussionRevision
    }

    private fun persistProgress(
        percent: Float,
        nowMs: Long,
        surviveCancellation: Boolean = false,
    ) {
        lastSavedProgress = percent
        lastProgressSaveAtMs = nowMs
        viewModelScope.launch {
            if (surviveCancellation) {
                // onPause/onDestroy 刷盘时 ViewModel 可能马上被 clear；此写入不能随 viewModelScope 取消。
                withContext(NonCancellable) {
                    articleActions.updateReadProgress(boundUrl, percent)
                }
            } else {
                articleActions.updateReadProgress(boundUrl, percent)
            }
        }
    }

    fun collectArticle() {
        val snapshot = _uiState.value
        if (snapshot.isCollectInFlight) return
        if (snapshot.collected) {
            _uiEvents.trySend(ReaderUiEvent.CollectFeedback(true))
            return
        }
        _uiState.update { it.copy(isCollectInFlight = true) }
        val resolvedTitle = resolvedTitle()
        viewModelScope.launch {
            val result = articleActions.collect(
                articleId = boundArticleId,
                title = resolvedTitle,
                url = boundUrl,
            )
            _uiState.update { it.copy(isCollectInFlight = false) }
            when (result) {
                is AppResult.Success -> _uiEvents.trySend(ReaderUiEvent.CollectFeedback(true))
                is AppResult.Error -> _uiEvents.trySend(ReaderUiEvent.ShowMessage(result.message))
            }
        }
    }

    fun uncollectArticle() {
        val snapshot = _uiState.value
        if (snapshot.isCollectInFlight) return
        if (!snapshot.collected) {
            _uiEvents.trySend(ReaderUiEvent.CollectFeedback(false))
            return
        }
        _uiState.update { it.copy(isCollectInFlight = true) }
        viewModelScope.launch {
            val result = articleActions.uncollect(
                articleId = boundArticleId,
                collectId = boundCollectId,
                url = boundUrl,
            )
            _uiState.update { it.copy(isCollectInFlight = false) }
            when (result) {
                is AppResult.Success -> _uiEvents.trySend(ReaderUiEvent.CollectFeedback(false))
                is AppResult.Error -> _uiEvents.trySend(ReaderUiEvent.ShowMessage(result.message))
            }
        }
    }

    fun toggleReadLater() {
        val currentReadLater = _uiState.value.readLater
        val resolvedTitle = resolvedTitle()
        viewModelScope.launch {
            when (
                val result = articleActions.toggleReadLater(
                    currentlyReadLater = currentReadLater,
                    title = resolvedTitle,
                    url = boundUrl,
                )
            ) {
                is AppResult.Success -> {
                    val resId = if (result.data) {
                        R.string.reader_action_read_later
                    } else {
                        R.string.reader_action_read_later_remove
                    }
                    _uiEvents.trySend(ReaderUiEvent.ShowMessageRes(resId))
                }

                is AppResult.Error -> {
                    _uiEvents.trySend(ReaderUiEvent.ShowMessage(result.message))
                }
            }
        }
    }

    fun showPageError(
        message: String,
        httpStatusCode: Int? = null,
        url: String = resolvedUrl(),
    ) {
        _uiState.update {
            it.copy(
                pageState = ReaderPageState.Error(
                    message = message,
                    httpStatusCode = httpStatusCode,
                    url = url.ifBlank { boundUrl },
                ),
            )
        }
    }

    fun resolvedUrl(): String =
        _uiState.value.activeDocument?.sourceUrl?.takeIf { it.isNotBlank() } ?: boundUrl

    fun resolvedTitle(): String =
        _uiState.value.activeDocument?.title?.takeIf { it.isNotBlank() }
            ?: _uiState.value.title.ifBlank { boundUrl }

    companion object {
        private const val HTTP_NOT_FOUND = 404
        private const val HTTP_GONE = 410
        private const val MIN_RESTORE_PROGRESS = 0.02f
        private const val MAX_RESTORE_PROGRESS = 0.98f
        private const val PROGRESS_MIN_DELTA = 0.02f
        private const val PROGRESS_THROTTLE_MS = 1_000L

        fun factory(
            readerRepository: WanReaderRepository,
            articleActions: ArticleActionDelegate,
            anchorStore: WanDiscussionAnchorStore,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ReaderViewModel(
                    readerRepository = readerRepository,
                    articleActions = articleActions,
                    anchorStore = anchorStore,
                ) as T
        }
    }
}
