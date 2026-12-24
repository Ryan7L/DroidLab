package per.goweii.wanandroid.feature.article

import com.crayon.web.util.ContentUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import per.goweii.wanandroid.data.repository.ReadLaterRepository
import per.goweii.wanandroid.data.repository.ReadRecordRepository
import per.goweii.wanandroid.result.AppResult
import per.goweii.wanandroid.result.runCatchingResult
import per.goweii.wanandroid.web.state.ArticleCollectStore
import per.goweii.wanandroid.data.local.model.ReadRecordModel
import kotlin.math.roundToInt

/**
 * 阅读页与原网页共享的文章业务委托（纯数据/状态编排，不持有 Activity 或 View 引用）。
 *
 * 统一封装收藏、稍后读、阅读历史与阅读进度持久化，消除 `ReaderActivity` 与 `WebActivity` 间的重复实现。
 */
class ArticleActionDelegate(
    private val collectStore: ArticleCollectStore,
    private val readLaterRepository: ReadLaterRepository,
    private val readRecordRepository: ReadRecordRepository,
) {
    fun seedCollect(
        articleId: Int,
        collectId: Int,
        url: String,
        collected: Boolean,
    ) {
        if (articleId > 0) {
            collectStore.seedArticle(articleId, collected)
        } else if (url.isNotBlank()) {
            collectStore.seedWebsite(url, collectId, collected)
        }
    }

    fun observeCollected(
        articleId: Int,
        url: String,
        initialCollected: Boolean = false,
    ): Flow<Boolean> = collectStore.observe(
        articleId = articleId,
        url = url,
        initialCollected = initialCollected,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeReadLater(urlFlow: Flow<String>): Flow<Boolean> = urlFlow
        .map { it.trim() }
        .distinctUntilChanged()
        .flatMapLatest { url ->
            if (url.isEmpty()) flowOf(false) else readLaterRepository.observeExists(url)
        }
        .distinctUntilChanged()

    suspend fun collect(
        articleId: Int,
        title: String,
        url: String,
    ): AppResult<Unit> = collectStore.collect(
        articleId = articleId,
        title = title,
        url = url,
    )

    suspend fun uncollect(
        articleId: Int,
        collectId: Int,
        url: String,
    ): AppResult<Unit> = collectStore.uncollect(
        articleId = articleId,
        fallbackCollectId = collectId,
        url = url,
    )

    /** 切换稍后读状态，真实传播数据库异常（仅成功后返回最新状态，绝不假成功）。 */
    suspend fun toggleReadLater(
        currentlyReadLater: Boolean,
        title: String,
        url: String,
    ): AppResult<Boolean> {
        val normalizedUrl = url.trim()
        if (normalizedUrl.isEmpty()) {
            return AppResult.Error("无效的网页地址")
        }
        return runCatchingResult {
            if (currentlyReadLater) {
                readLaterRepository.remove(normalizedUrl)
                false
            } else {
                readLaterRepository.add(title.ifBlank { normalizedUrl }, normalizedUrl)
                true
            }
        }
    }

    suspend fun recordReadHistory(url: String, title: String) {
        val normalizedUrl = url.trim()
        if (!ContentUtils.isHttpOrHttps(normalizedUrl)) return
        runCatchingResult {
            readRecordRepository.addOrUpdate(title.ifBlank { normalizedUrl }, normalizedUrl)
        }
    }

    suspend fun updateReadHistoryTitle(url: String, title: String) {
        val normalizedUrl = url.trim()
        val normalizedTitle = title.trim()
        if (!ContentUtils.isHttpOrHttps(normalizedUrl) || normalizedTitle.isEmpty()) return
        runCatchingResult {
            readRecordRepository.updateTitle(normalizedUrl, normalizedTitle)
        }
    }

    /** 查询本地保存的阅读进度百分比（范围 `0f..1f`）。 */
    suspend fun findReadProgress(url: String): Float {
        val normalizedUrl = url.trim()
        if (!ContentUtils.isHttpOrHttps(normalizedUrl)) return 0f
        return when (val result = runCatchingResult { readRecordRepository.findByLink(normalizedUrl) }) {
            is AppResult.Success -> result.data?.percentFloat ?: 0f
            is AppResult.Error -> 0f
        }
    }

    /** 将 `0f..1f` 进度换算为 `ReadRecordModel` 的 `0..10000` 精度并更新数据库。 */
    suspend fun updateReadProgress(url: String, percentFloat: Float) {
        val normalizedUrl = url.trim()
        if (!ContentUtils.isHttpOrHttps(normalizedUrl)) return
        val scaled = (percentFloat.coerceIn(0f, 1f) * ReadRecordModel.MAX_PERCENT).roundToInt()
        if (scaled <= 0) return
        runCatchingResult {
            readRecordRepository.updatePercent(normalizedUrl, scaled)
        }
    }
}
