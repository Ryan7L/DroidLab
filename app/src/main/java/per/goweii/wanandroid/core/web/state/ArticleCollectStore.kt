package per.goweii.wanandroid.core.web.state

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.result.onSuccess
import per.goweii.wanandroid.data.repository.ArticleRepository

/**
 * 站外网址收藏状态快照（按 URL 归档，保存服务端返回的收藏记录 ID 以便准确取消收藏）。
 */
data class WebsiteCollectEntry(
    val collectId: Int = -1,
    val collected: Boolean = false,
)

private data class CollectStoreSnapshot(
    val sessionEpoch: Long = 0L,
    val isLoggedOut: Boolean = false,
    val articles: Map<Int, Boolean> = emptyMap(),
    val websites: Map<String, WebsiteCollectEntry> = emptyMap(),
)

/**
 * 跨页面共享的文章 / 站外网址收藏状态仓库。
 *
 * - 引入 `sessionEpoch` 登录会话版本号与 `isLoggedOut` 标记：
 *   - 退出登录时递增版本号并清空旧表，已打开页面统一收敛为未收藏（不再回退到旧 Intent 的 `initialCollected`）；
 *   - 切换新账号登录后递增版本号并清空旧表，允许新账号按接口真实状态重新 seed，且废弃切号前在途请求的写回；
 * - 同一文章/URL 的并发收藏与取消操作通过固定分段锁串行化，内存严格有界（上限 [MAX_TRACKED_ENTRIES] 条）。
 */
class ArticleCollectStore(
    private val articleRepository: ArticleRepository,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val _state = MutableStateFlow(CollectStoreSnapshot())
    private val stripeLocks = Array(LOCK_STRIPES) { Mutex() }
    
    init {
        scope.launch {
            eventBus.events.collect { event ->
                when (event) {
                    is AppEvent.ArticleCollectChanged -> {
                        val targetId =
                            (event.originId?.takeIf { it > 0 } ?: event.articleId).toInt()
                        if (targetId > 0) {
                            _state.update { current ->
                                if (current.isLoggedOut) {
                                    current
                                } else {
                                    current.copy(
                                        articles = putBounded(
                                            current.articles,
                                            targetId,
                                            event.collected
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    
                    is AppEvent.AuthStateChanged -> {
                        onAuthStateChanged(isLoggedIn = event.isLoggedIn)
                    }
                    
                    else -> Unit
                }
            }
        }
    }
    
    /** 写入文章初始收藏状态（仅当前会话内尚无记录且未处于已登出状态时写入）。 */
    fun seedArticle(articleId: Int, collected: Boolean) {
        if (articleId <= 0) return
        _state.update { current ->
            if (current.isLoggedOut || current.articles.containsKey(articleId)) {
                current
            } else {
                current.copy(articles = putBounded(current.articles, articleId, collected))
            }
        }
    }
    
    /** 写入站外网址初始收藏状态（已有记录时仅补全缺失的 `collectId`）。 */
    fun seedWebsite(url: String, collectId: Int, collected: Boolean) {
        val key = normalizeUrl(url)
        if (key.isEmpty()) return
        _state.update { current ->
            if (current.isLoggedOut) return@update current
            val existing = current.websites[key]
            when {
                existing == null -> current.copy(
                    websites = putBounded(
                        current.websites,
                        key,
                        WebsiteCollectEntry(collectId, collected)
                    ),
                )
                
                existing.collectId <= 0 && collectId > 0 -> current.copy(
                    websites = putBounded(
                        current.websites,
                        key,
                        existing.copy(collectId = collectId)
                    ),
                )
                
                else -> current
            }
        }
    }
    
    /** 持续观察指定文章或站外网址的收藏状态。 */
    fun observe(
        articleId: Int,
        url: String,
        initialCollected: Boolean = false,
    ): Flow<Boolean> = if (articleId > 0) {
        observeArticle(articleId, initialCollected)
    } else {
        observeWebsite(url, initialCollected)
    }
    
    fun observeArticle(articleId: Int, initialCollected: Boolean = false): Flow<Boolean> {
        val observedEpoch = _state.value.sessionEpoch
        return _state
            .map { snapshot ->
                when {
                    snapshot.isLoggedOut -> false
                    snapshot.articles.containsKey(articleId) -> snapshot.articles.getValue(articleId)
                    snapshot.sessionEpoch == observedEpoch -> initialCollected
                    else -> false
                }
            }
            .distinctUntilChanged()
    }
    
    fun observeWebsite(url: String, initialCollected: Boolean = false): Flow<Boolean> {
        val key = normalizeUrl(url)
        val observedEpoch = _state.value.sessionEpoch
        return _state
            .map { snapshot ->
                when {
                    snapshot.isLoggedOut -> false
                    snapshot.websites.containsKey(key) -> snapshot.websites.getValue(key).collected
                    snapshot.sessionEpoch == observedEpoch -> initialCollected
                    else -> false
                }
            }
            .distinctUntilChanged()
    }
    
    fun isCollected(articleId: Int, url: String, fallback: Boolean = false): Boolean {
        val snapshot = _state.value
        if (snapshot.isLoggedOut) return false
        return if (articleId > 0) {
            snapshot.articles[articleId] ?: fallback
        } else {
            snapshot.websites[normalizeUrl(url)]?.collected ?: fallback
        }
    }
    
    /** 收藏文章或站外网址，按条目串行化并校验会话版本，避免切号/登出前在途结果回写。 */
    suspend fun collect(
        articleId: Int,
        title: String,
        url: String,
    ): AppResult<Unit> {
        val lockKey = if (articleId > 0) "a:$articleId" else "w:${normalizeUrl(url)}"
        return lockFor(lockKey).withLock {
            val requestEpoch = _state.value.sessionEpoch
            if (articleId > 0) {
                return@withLock articleRepository.collectArticle(articleId, emitEvent = false)
                    .onSuccess {
                        val committed = commitIfSameSession(requestEpoch) { snapshot ->
                            snapshot.copy(articles = putBounded(snapshot.articles, articleId, true))
                        }
                        if (committed) {
                            eventBus.tryPost(
                                AppEvent.ArticleCollectChanged(
                                    articleId.toLong(),
                                    true
                                )
                            )
                        }
                    }
            }
            val key = normalizeUrl(url)
            if (key.isEmpty()) {
                return@withLock AppResult.Error("无效的网页地址，无法收藏")
            }
            when (val result = articleRepository.collectWebsite(title.ifBlank { key }, key)) {
                is AppResult.Success -> {
                    commitIfSameSession(requestEpoch) { snapshot ->
                        snapshot.copy(
                            websites = putBounded(
                                snapshot.websites,
                                key,
                                WebsiteCollectEntry(collectId = result.data.id, collected = true),
                            ),
                        )
                    }
                    AppResult.Success(Unit)
                }
                
                is AppResult.Error -> result
            }
        }
    }
    
    /** 取消收藏文章或站外网址；缺少有效 ID 时返回失败，不再伪装成功。 */
    suspend fun uncollect(
        articleId: Int,
        fallbackCollectId: Int = -1,
        url: String,
    ): AppResult<Unit> {
        val lockKey = if (articleId > 0) "a:$articleId" else "w:${normalizeUrl(url)}"
        return lockFor(lockKey).withLock {
            val requestEpoch = _state.value.sessionEpoch
            if (articleId > 0) {
                return@withLock articleRepository.uncollectArticle(articleId, emitEvent = false)
                    .onSuccess {
                        val committed = commitIfSameSession(requestEpoch) { snapshot ->
                            snapshot.copy(
                                articles = putBounded(
                                    snapshot.articles,
                                    articleId,
                                    false
                                )
                            )
                        }
                        if (committed) {
                            eventBus.tryPost(
                                AppEvent.ArticleCollectChanged(
                                    articleId.toLong(),
                                    false
                                )
                            )
                        }
                    }
            }
            val key = normalizeUrl(url)
            val resolvedCollectId = _state.value.websites[key]?.collectId?.takeIf { it > 0 }
                ?: fallbackCollectId
            if (resolvedCollectId <= 0) {
                return@withLock AppResult.Error("缺少收藏记录 ID，无法取消收藏")
            }
            articleRepository.uncollectWebsite(resolvedCollectId).onSuccess {
                if (key.isNotEmpty()) {
                    commitIfSameSession(requestEpoch) { snapshot ->
                        snapshot.copy(
                            websites = putBounded(
                                snapshot.websites,
                                key,
                                WebsiteCollectEntry(collectId = -1, collected = false),
                            ),
                        )
                    }
                }
            }
        }
    }
    
    /** 账号登出或切换新账号时递增会话版本并清空旧状态表。 */
    fun onAuthStateChanged(isLoggedIn: Boolean) {
        _state.update { current ->
            CollectStoreSnapshot(
                sessionEpoch = current.sessionEpoch + 1L,
                isLoggedOut = !isLoggedIn,
                articles = emptyMap(),
                websites = emptyMap(),
            )
        }
    }
    
    fun clearOnLogout() = onAuthStateChanged(isLoggedIn = false)
    
    private inline fun commitIfSameSession(
        expectedEpoch: Long,
        crossinline transform: (CollectStoreSnapshot) -> CollectStoreSnapshot,
    ): Boolean {
        var committed = false
        _state.update { current ->
            if (current.sessionEpoch == expectedEpoch && !current.isLoggedOut) {
                committed = true
                transform(current)
            } else {
                committed = false
                current
            }
        }
        return committed
    }
    
    private fun <K, V> putBounded(source: Map<K, V>, key: K, value: V): Map<K, V> {
        val result = LinkedHashMap<K, V>(source.size + 1)
        for ((k, v) in source) {
            if (k != key) result[k] = v
        }
        result[key] = value
        while (result.size > MAX_TRACKED_ENTRIES) {
            val oldest = result.entries.firstOrNull()?.key ?: break
            result.remove(oldest)
        }
        return result
    }
    
    private fun lockFor(key: String): Mutex =
        stripeLocks[(key.hashCode() and Int.MAX_VALUE) % stripeLocks.size]
    
    private fun normalizeUrl(url: String): String = url.trim()
    
    companion object {
        private const val LOCK_STRIPES = 32
        internal const val MAX_TRACKED_ENTRIES = 500
    }
}
