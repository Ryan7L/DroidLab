package per.goweii.refactory.web.wan.reader

import per.goweii.refactory.web.wan.reader.rules.ReaderRuleSnapshot
import per.goweii.refactory.web.wan.reader.rules.WanReaderRuleRegistry
import com.crayon.web.reader.ReaderPipeline
import com.crayon.web.reader.extract.ArticleExtractor
import com.crayon.web.reader.extract.ReadabilityExtractor
import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.reader.model.ReaderResult
import com.crayon.web.reader.normalize.ArticleNormalizer
import com.crayon.web.reader.sanitize.ArticleSanitizer
import com.crayon.web.util.ContentUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 阅读文档加载结果。 */
sealed interface ReaderLoadResult {
    /** 加载成功，[fromCache] 标识结果是否命中本地磁盘缓存。 */
    data class Success(
        val document: ArticleDocument,
        val fromCache: Boolean,
    ) : ReaderLoadResult

    /** 抓取或正文提取失败，[message] 供阅读页展示错误引导。 */
    data class Failure(val message: String) : ReaderLoadResult
}

/**
 * WanAndroid 阅读仓库：编排规则快照刷新、磁盘缓存校验、HTML 抓取与通用正文提取管线。
 */
class WanReaderRepository(
    private val fetcher: WanArticleFetcher = WanArticleFetcher(),
    private val store: WanArticleStore,
    private val ruleRegistry: WanReaderRuleRegistry,
    private val fallbackExtractor: ArticleExtractor = ReadabilityExtractor(),
) {
    private val pipeline = ReaderPipeline(
        fallbackExtractor = fallbackExtractor,
    )

    /**
     * 加载指定 [url] 的阅读文档：优先命中有效磁盘缓存，未命中时抓取并在 Default 调度器提取清洗正文。
     */
    suspend fun load(url: String): ReaderLoadResult {
        if (!ContentUtils.isHttpOrHttps(url)) {
            return ReaderLoadResult.Failure("仅支持 http/https 网页")
        }

        // 只触发后台刷新，不阻塞文章加载；刷新完成后下一次加载即使用新规则。
        ruleRegistry.refreshIfStale()
        val ruleSnapshot = ruleRegistry.currentSnapshot()

        val cachedDocument = store.load(url)
        if (cachedDocument != null && isCacheUsable(cachedDocument, ruleSnapshot)) {
            return ReaderLoadResult.Success(cachedDocument, fromCache = true)
        }

        val fetchResult = fetcher.fetch(url)
        if (fetchResult is FetchResult.Failure) {
            return ReaderLoadResult.Failure(fetchResult.message)
        }
        val fetchedPage = (fetchResult as FetchResult.Success).page
        val extractionResult = withContext(Dispatchers.Default) {
            pipeline.extract(
                page = FetchedPage(
                    requestedUrl = url,
                    finalUrl = fetchedPage.finalUrl,
                    html = fetchedPage.html,
                    contentType = fetchedPage.contentType,
                    charset = fetchedPage.charset,
                ),
                siteExtractors = ruleSnapshot.extractors,
                ruleSetVersion = ruleSnapshot.version,
            )
        }
        return when (extractionResult) {
            is ReaderResult.Success -> {
                store.save(url, extractionResult.document)
                ReaderLoadResult.Success(extractionResult.document, fromCache = false)
            }

            is ReaderResult.Failure -> ReaderLoadResult.Failure(
                "无法提取正文，请查看原网页",
            )
        }
    }

    /**
     * 校验磁盘缓存是否仍可复用：同时验证 TTL、清洗/规范化版本、规则集版本、正文完整性与提取器版本。
     */
    private fun isCacheUsable(document: ArticleDocument, ruleSnapshot: ReaderRuleSnapshot): Boolean {
        val cacheAgeMs = System.currentTimeMillis() - document.meta.extractedAt
        // 系统时钟回拨（cacheAgeMs < 0）同样视为失效，防止旧缓存无限期滞留。
        if (cacheAgeMs < 0 || cacheAgeMs > CACHE_TTL_MS) return false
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
        /** 磁盘缓存有效期（6 小时，单位：毫秒）。 */
        const val CACHE_TTL_MS = 6L * 60L * 60L * 1000L
    }
}
