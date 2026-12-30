package per.goweii.wanandroid.core.web.reader.rules

import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.web.reader.site.AiHotSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.CsdnSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.DevToSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.DiscourseSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.FreeBufSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.GitHubSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.HackerNewsSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.HelloGitHubSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.HuggingFaceSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.JianshuSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.JuejinSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.OsChinaSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.SspaiSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.StackOverflowSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.V2exSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.WanAndroidSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.WanQuestionSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.WechatSiteExtractor
import per.goweii.wanandroid.core.web.reader.site.WuaipojieSiteExtractor
import per.goweii.wanandroid.data.remote.ApiRegistry
import per.goweii.wanandroid.data.remote.dto.developer.ReaderRuleDto
import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 不可变的站点提取器快照。
 *
 * @property extractors 按优先级排布的提取器列表（远程覆盖在前、内置保底在后）。
 * @property version 规则集合的 SHA-256 指纹，用于判定文章磁盘缓存是否需要失效重提。
 */
data class ReaderRuleSnapshot(
    val extractors: List<SiteExtractor>,
    val version: String,
)

/**
 * 站点规则仓库：内置规则保底 + 远程规则覆盖。
 *
 * - 远程配置来自既有 `config/reader_rules.json`；服务器下发的新 selector 优先于内置提取器；
 * - 最近一次成功规则保存在本地，网络失败时继续使用；
 * - 每次打开文章时会触发有节流阈值的后台刷新，远程规则变化后通过 version 让旧正文缓存失效。
 */
class WanReaderRuleRegistry(
    private val store: WanReaderRuleStore,
    private val remoteLoader: suspend () -> List<ReaderRuleDto>? = {
        val response = ApiRegistry.developerApi.getReaderRules()
        if (response.isSuccess) response.data.orEmpty() else null
    },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val builtInExtractors: List<SiteExtractor> = listOf(
        WechatSiteExtractor(),
        CsdnSiteExtractor(),
        JianshuSiteExtractor(),
        JuejinSiteExtractor(),
        WanAndroidSiteExtractor(),
        WanQuestionSiteExtractor,
        GitHubSiteExtractor(),
        V2exSiteExtractor(),
        HelloGitHubSiteExtractor(),
        AiHotSiteExtractor(),
        HackerNewsSiteExtractor(),
        HuggingFaceSiteExtractor(),
        StackOverflowSiteExtractor(),
        DevToSiteExtractor(),
        OsChinaSiteExtractor(),
        DiscourseSiteExtractor(),
        WuaipojieSiteExtractor(),
        FreeBufSiteExtractor(),
        SspaiSiteExtractor(),
    )

    /** 单飞并发控制，防止短时间内多次进入文章页触发重叠的规则拉取请求。 */
    private val isRefreshing = AtomicBoolean(false)

    @Volatile
    private var lastRefreshAttemptMs: Long = 0L

    @Volatile
    private var snapshot: ReaderRuleSnapshot = buildSnapshot(emptyList())

    init {
        val cached = runCatching { store.load() }.getOrNull()
        if (cached != null) {
            snapshot = buildSnapshot(WanReaderRuleMapper.map(cached.rules))
            lastRefreshAttemptMs = cached.fetchedAt
        }
    }

    /** 返回当前内存中的最新规则快照（无锁读）。 */
    fun currentSnapshot(): ReaderRuleSnapshot = snapshot

    /**
     * 触发后台刷新；调用方不会等待网络。频繁调用由时间阈值和单飞标记限制。
     */
    fun refreshIfStale() {
        val nowMs = clock()
        // 仅在间隔落在 [0, REFRESH_INTERVAL_MS) 时跳过；时钟回拨（差值 < 0）允许重新刷新。
        if (nowMs - lastRefreshAttemptMs in 0 until REFRESH_INTERVAL_MS) return
        if (!isRefreshing.compareAndSet(false, true)) return
        lastRefreshAttemptMs = nowMs
        scope.launch {
            try {
                fetchAndApply()
            } finally {
                isRefreshing.set(false)
            }
        }
    }

    /**
     * 立即刷新并等待完成，供测试或后续显式刷新入口使用；若已有刷新在途则直接返回 `false`。
     */
    suspend fun refreshNow(): Boolean {
        if (!isRefreshing.compareAndSet(false, true)) return false
        lastRefreshAttemptMs = clock()
        return try {
            fetchAndApply()
        } finally {
            isRefreshing.set(false)
        }
    }

    /** 拉取远程规则、重建快照并持久化到本地缓存；失败时保持现有快照不变。 */
    private suspend fun fetchAndApply(): Boolean {
        val rules = try {
            remoteLoader()
        } catch (cancellationException: CancellationException) {
            throw cancellationException
        } catch (exception: Exception) {
            AppLogger.w("Fetch remote reader rules failed: ${exception.message}", tag = TAG)
            null
        } ?: return false

        return try {
            val remoteExtractors = WanReaderRuleMapper.map(rules)
            snapshot = buildSnapshot(remoteExtractors)
            store.save(rules, clock())
            AppLogger.d(
                "Reader rules applied: remoteRules=${rules.size}, extractors=${remoteExtractors.size}",
                tag = TAG,
            )
            true
        } catch (exception: Exception) {
            AppLogger.w("Apply remote reader rules failed: ${exception.message}", tag = TAG)
            false
        }
    }

    /** 合并远程规则与内置提取器，为远程规则挂接同平台元数据兜底，并生成快照版本指纹。 */
    private fun buildSnapshot(remoteExtractors: List<SiteExtractor>): ReaderRuleSnapshot {
        val wrappedRemoteExtractors = remoteExtractors.map { remote ->
            val fallback = builtInExtractors.firstOrNull { it.siteId == remote.siteId }
            if (fallback == null) remote else MetadataFallbackSiteExtractor(remote, fallback)
        }
        val extractors = wrappedRemoteExtractors + builtInExtractors
        val version = ContentUtils.sha256Hex(
            extractors.joinToString("|") { "${it.id}:${it.version}:${it.priority}" },
        )
        return ReaderRuleSnapshot(extractors = extractors, version = version)
    }

    companion object {
        /** 后台刷新最小节流间隔（毫秒）；规则变更后打开下一篇文章时生效。 */
        const val REFRESH_INTERVAL_MS = 60 * 1000L
        private const val TAG = "WanReaderRuleRegistry"
    }
}

/**
 * 远程规则负责标题/正文/字段选择器；当远程配置没有提供作者或时间选择器（例如微信日期来自页面脚本）时，
 * 用同平台内置提取器的 metadata 补全，避免热更新后阅读页丢失作者/日期。
 */
private class MetadataFallbackSiteExtractor(
    private val primary: SiteExtractor,
    private val fallback: SiteExtractor,
) : SiteExtractor by primary {

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val primaryArticle = primary.extract(page) ?: return null
        if (primaryArticle.byline != null && primaryArticle.publishedAt != null) return primaryArticle
        val fallbackArticle = runCatching { fallback.extract(page) }.getOrNull() ?: return primaryArticle
        return primaryArticle.copy(
            byline = primaryArticle.byline ?: fallbackArticle.byline,
            publishedAt = primaryArticle.publishedAt ?: fallbackArticle.publishedAt,
        )
    }
}
