package per.goweii.wanandroid.core.web.reader

import com.crayon.web.reader.ReaderPipeline
import com.crayon.web.reader.extract.ArticleExtractor
import com.crayon.web.reader.extract.ReadabilityExtractor
import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.reader.model.ReaderResult
import com.crayon.web.reader.normalize.ArticleNormalizer
import com.crayon.web.reader.sanitize.ArticleSanitizer
import com.crayon.web.util.ContentUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionLoadState
import per.goweii.wanandroid.core.web.reader.discussion.ReaderDiscussion
import per.goweii.wanandroid.core.web.reader.discussion.WanDiscussionMapper
import per.goweii.wanandroid.core.web.reader.rules.ReaderRuleSnapshot
import per.goweii.wanandroid.core.web.reader.rules.WanReaderRuleRegistry
import per.goweii.wanandroid.core.web.reader.site.WanQuestionSiteExtractor
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.dto.wan.WendaCommentDto
import per.goweii.wanandroid.data.repository.ArticleRepository
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration.Companion.milliseconds

/** 阅读文档加载结果。 */
sealed interface ReaderLoadResult {
    /** 加载成功，[fromCache] 标识结果是否命中本地磁盘缓存。 */
    data class Success(
        val document: ArticleDocument,
        val fromCache: Boolean,
        val discussion: ReaderDiscussion? = null,
    ) : ReaderLoadResult
    
    /** 抓取或正文提取失败，[message] 供阅读页展示错误引导，[httpStatusCode] 保留 HTTP 状态码。 */
    data class Failure(
        val message: String,
        val httpStatusCode: Int? = null,
    ) : ReaderLoadResult
}

/**
 * WanAndroid 阅读仓库：编排规则快照刷新、磁盘缓存校验、HTML 抓取与通用正文提取管线。
 *
 * - 同一 URL 按 Key 串行合并在途加载，避免重复抓取；
 * - 缓存内容完整性校验（SHA-256）全部在后台调度器执行，不阻塞主线程；
 * - 监听登出事件清理本地缓存，避免切换账号后读到上一账号的带 Cookie 正文。
 */
class WanReaderRepository(
    private val articleRepository: ArticleRepository,
    private val fetcher: WanArticleFetcher = WanArticleFetcher(),
    private val store: WanArticleStore,
    private val ruleRegistry: WanReaderRuleRegistry,
    private val fallbackExtractor: ArticleExtractor = ReadabilityExtractor(),
    eventBus: FlowEventBus<AppEvent> = AppEventBus,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val pipeline = ReaderPipeline(
        fallbackExtractor = fallbackExtractor,
    )
    private val stripeLocks = Array(LOCK_STRIPES) { Mutex() }
    private val sessionEpoch = AtomicLong(0L)
    
    init {
        scope.launch {
            store.pruneExpiredAndOversized(CACHE_TTL_MS)
        }
        scope.launch {
            eventBus.events.collect { event ->
                if (event is AppEvent.AuthStateChanged) {
                    sessionEpoch.incrementAndGet()
                    store.rotateNamespace()
                    store.cleanupStaleNamespaces()
                }
            }
        }
    }
    
    /**
     * 一次性加载最终阅读文档（直接复用 [loadProgressive] 最终结果，避免两套并行逻辑漂移）。
     */
    suspend fun load(url: String, forceRefresh: Boolean = false): ReaderLoadResult =
        loadProgressive(url, forceRefresh).last()
    
    /**
     * 渐进式加载阅读文档：
     * - 普通文章直接发射一次结果；
     * - 问答页在题干已就绪而回答仍在拉取时，先发射 `DiscussionLoadState.LOADING` 立即展示题干，
     *   回答接口返回后再发射最终讨论数据，避免磁盘缓存命中题干后仍被 6 秒超时阻塞。
     */
    fun loadProgressive(url: String, forceRefresh: Boolean = false): Flow<ReaderLoadResult> =
        channelFlow {
            val requestedId = WanQuestionSiteExtractor.questionId(url.trim())
            val pending = requestedId?.let { id -> async { fetchAnswers(id) } }
            val result = loadDocument(url, forceRefresh)
            if (result !is ReaderLoadResult.Success || result.document.meta.parserId != WanQuestionSiteExtractor.id) {
                pending?.cancel()
                send(result)
                return@channelFlow
            }
            val doc = result.document
            val questionId = WanQuestionSiteExtractor.questionId(doc.finalUrl)
            if (questionId != requestedId) pending?.cancel()
            if (questionId == null) {
                send(result)
                return@channelFlow
            }
            val needsLoadingFrame =
                pending == null || questionId != requestedId || !pending.isCompleted
            if (needsLoadingFrame) {
                send(
                    result.copy(
                        discussion = ReaderDiscussion(
                            answers = emptyList(),
                            incomplete = true,
                            loadState = DiscussionLoadState.LOADING,
                        ),
                    ),
                )
            }
            val comments = if (pending != null && questionId == requestedId) {
                pending.await()
            } else {
                fetchAnswers(questionId)
            }
            val discussion = mapCommentsToDiscussion(comments, questionId, doc.finalUrl)
            send(result.copy(discussion = discussion))
        }
    
    /** 局部重新拉取指定问答的回答列表（用于回答加载失败后的原地重试，不重刷题干）。 */
    suspend fun loadDiscussion(questionId: Int, finalUrl: String): ReaderDiscussion {
        val comments = fetchAnswers(questionId)
        return mapCommentsToDiscussion(comments, questionId, finalUrl)
    }
    
    /**
     * 将从已加载原网页 DOM 中恢复的正文（如掘金反爬首次降级后恢复）写入当前会话命名空间缓存，
     * 避免二次打开重复提取；写入前对齐规则集指纹并遵循会话隔离。
     */
    suspend fun cacheRecoveredDocument(requestedUrl: String, document: ArticleDocument) {
        val normalizedUrl = requestedUrl.trim()
        if (!ContentUtils.isHttpOrHttps(normalizedUrl)) return
        val ruleSnapshot = ruleRegistry.currentSnapshot()
        val matchedExtractor = ruleSnapshot.extractors.firstOrNull {
            it.id == document.meta.parserId && it.version == document.meta.parserVersion
        }
        val stampedDocument = if (matchedExtractor != null) {
            document.copy(meta = document.meta.copy(ruleSetVersion = ruleSnapshot.version))
        } else {
            document
        }
        val lock = stripeLocks[(normalizedUrl.hashCode() and Int.MAX_VALUE) % stripeLocks.size]
        lock.withLock {
            val requestEpoch = sessionEpoch.get()
            val requestNamespace = store.currentNamespace()
            if (sessionEpoch.get() == requestEpoch && store.currentNamespace() == requestNamespace) {
                store.save(
                    requestedUrl = normalizedUrl,
                    document = stampedDocument,
                    maxAgeMs = CACHE_TTL_MS,
                    namespace = requestNamespace,
                )
            }
        }
    }
    
    private suspend fun mapCommentsToDiscussion(
        comments: AppResult<PageDto<WendaCommentDto>>?,
        questionId: Int,
        finalUrl: String,
    ): ReaderDiscussion = if (comments is AppResult.Success) {
        withContext(Dispatchers.Default) {
            WanDiscussionMapper.map(comments.data, questionId, finalUrl)
                .copy(loadState = DiscussionLoadState.READY)
        }
    } else {
        ReaderDiscussion(
            answers = emptyList(),
            incomplete = true,
            loadState = DiscussionLoadState.FAILED,
        )
    }
    
    // 缓存命中也刷新回答，保留服务端的用户置顶顺序，不将回答写入题干缓存。
    private suspend fun fetchAnswers(questionId: Int) = withTimeoutOrNull(ANSWER_TIMEOUT_MS.milliseconds) {
        articleRepository.getWendaComments(questionId)
    }
    
    private suspend fun loadDocument(url: String, forceRefresh: Boolean): ReaderLoadResult {
        val normalizedUrl = url.trim()
        if (!ContentUtils.isHttpOrHttps(normalizedUrl)) {
            return ReaderLoadResult.Failure("仅支持 http/https 网页")
        }
        
        // 只触发后台刷新，不阻塞文章加载；刷新完成后下一次加载即使用新规则。
        ruleRegistry.refreshIfStale()
        val ruleSnapshot = ruleRegistry.currentSnapshot()
        
        // 同一 URL 并发加载按固定分段锁串行化：前序落盘后后续直接命中缓存，且锁表内存严格有界。
        val lock = stripeLocks[(normalizedUrl.hashCode() and Int.MAX_VALUE) % stripeLocks.size]
        return lock.withLock {
            val requestEpoch = sessionEpoch.get()
            val requestNamespace = store.currentNamespace()
            if (!forceRefresh) {
                val cachedDocument = store.load(normalizedUrl, namespace = requestNamespace)
                if (cachedDocument != null) {
                    val usable = withContext(Dispatchers.Default) {
                        isCacheUsable(cachedDocument, ruleSnapshot)
                    }
                    if (usable) {
                        return@withLock ReaderLoadResult.Success(cachedDocument, fromCache = true)
                    }
                }
            }
            
            val fetchResult = fetcher.fetch(normalizedUrl)
            if (fetchResult is FetchResult.Failure) {
                return@withLock ReaderLoadResult.Failure(
                    message = fetchResult.message,
                    httpStatusCode = fetchResult.httpStatusCode,
                )
            }
            (val finalUrl, val html, val contentType, val charset) = (fetchResult as FetchResult.Success).page
            val extractionResult = withContext(Dispatchers.Default) {
                pipeline.extract(
                    page = FetchedPage(
                        requestedUrl = normalizedUrl,
                        finalUrl = finalUrl,
                        html = html,
                        contentType = contentType,
                        charset = charset,
                    ),
                    siteExtractors = ruleSnapshot.extractors,
                    ruleSetVersion = ruleSnapshot.version,
                )
            }
            when (extractionResult) {
                is ReaderResult.Success -> {
                    // 仅当会话未变化且命名空间仍一致时落盘，即使极端竞态发生也只落入旧命名空间目录。
                    if (sessionEpoch.get() == requestEpoch && store.currentNamespace() == requestNamespace) {
                        store.save(
                            requestedUrl = normalizedUrl,
                            document = extractionResult.document,
                            maxAgeMs = CACHE_TTL_MS,
                            namespace = requestNamespace,
                        )
                    }
                    ReaderLoadResult.Success(extractionResult.document, fromCache = false)
                }
                
                is ReaderResult.Failure -> ReaderLoadResult.Failure(
                    "无法提取正文，请查看原网页",
                )
            }
        }
    }
    
    /**
     * 校验磁盘缓存是否仍可复用：同时验证 TTL、清洗/规范化版本、规则集版本、正文完整性与提取器版本。
     */
    private fun isCacheUsable(
        document: ArticleDocument,
        ruleSnapshot: ReaderRuleSnapshot
    ): Boolean {
        val cacheAgeMs = System.currentTimeMillis() - document.meta.extractedAt
        // 系统时钟回拨（cacheAgeMs < 0）同样视为失效，防止旧缓存无限期滞留。
        if (cacheAgeMs !in 0..CACHE_TTL_MS) return false
        if (document.meta.normalizerVersion != ArticleNormalizer.VERSION) return false
        if (document.meta.sanitizerVersion != ArticleSanitizer.VERSION) return false
        if (document.meta.ruleSetVersion != ruleSnapshot.version) return false
        if (document.meta.contentHash != ContentUtils.sha256Hex(document.contentHtml)) return false
        val parserId = document.meta.parserId
        if (parserId == fallbackExtractor.id) {
            return document.meta.parserVersion == fallbackExtractor.version
        }
        val extractor = ruleSnapshot.extractors.firstOrNull { it.id == parserId } ?: return false
        return document.meta.parserVersion == extractor.version
    }
    
    private companion object {
        const val LOCK_STRIPES = 64
        const val ANSWER_TIMEOUT_MS = 6_000L
        
        /** 磁盘缓存有效期（6 小时，单位：毫秒）。 */
        const val CACHE_TTL_MS = 6L * 60L * 60L * 1000L
    }
}
