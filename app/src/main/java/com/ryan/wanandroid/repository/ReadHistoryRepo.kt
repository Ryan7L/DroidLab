package com.ryan.wanandroid.repository

import androidx.room.withTransaction
import com.ryan.devdroid.data.datasource.local.room.DroidLabDb
import com.ryan.devdroid.data.datasource.local.room.dao.ReadHistoryDao
import com.ryan.devdroid.model.entity.ReadHistoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * 阅读历史数据仓库（Repository）
 *
 * 作为 ViewModel 与 DAO 之间的中间层，负责：
 * 1. 将数据库操作切换到 IO 线程（[Dispatchers.IO]），避免阻塞主线程
 * 2. 封装涉及多步操作的事务逻辑（通过 [withTransaction] 保证原子性）
 * 3. 通过 [Result] 包装返回值，统一成功/失败的处理方式
 * 4. 提供 [Flow] 接口实现数据库变化的实时响应
 * 5. 自动维护历史记录上限，防止数据库无限增长
 *
 * 使用示例（在 ViewModel 中）：
 * ```kotlin
 * private val readHistoryRepository = ReadHistoryRepository()
 *
 * // 记录阅读（在 onPageStarted 等回调中调用）
 * viewModelScope.launch {
 *     readHistoryRepository.recordReading(link, title, percent = 0f)
 * }
 *
 * // 更新进度（在阅读进度变化时调用）
 * viewModelScope.launch {
 *     readHistoryRepository.updateReadProgress(link, percent = 0.35f)
 * }
 *
 * // 实时监听历史列表
 * val historyList = readHistoryRepository.observeHistory(offset = 0, count = 20)
 *     .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
 * ```
 *
 * @param dao 阅读历史 DAO，默认从全局数据库单例获取，支持测试时注入 Mock DAO
 */
class ReadHistoryRepo(
    private val dao: ReadHistoryDao = DroidLabDb.instance.readHistoryDao()
) {

    // ─────────────────────────── 写操作 ───────────────────────────

    /**
     * 新增或更新一条阅读历史记录。
     *
     * 事务内执行以下逻辑（保证原子性）：
     * - 若该链接已有记录：更新标题和最近阅读时间，返回更新后的记录
     * - 若该链接无记录：创建新记录（首次阅读时间 = 最近阅读时间 = 当前时间）
     *
     * 写入成功后自动调用 [trimHistoryToMaxCount]，保证历史记录不超过上限。
     *
     * @param link    文章链接
     * @param title   文章标题
     * @param percent 当前阅读进度（0.0 ~ 1.0 的浮点数）
     * @return [Result.success] 携带最新的 [ReadHistoryEntity]；事务异常时返回 [Result.failure]
     */
    suspend fun addOrUpdateHistory(
        link: String, title: String, percent: Float
    ): Result<ReadHistoryEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val db = DroidLabDb.instance
            val result = db.withTransaction {
                dao.updateTitle(link, title)
                val existingRecord = dao.findByLink(link)
                if (existingRecord != null) {
                    // 已有记录：更新最近阅读时间
                    val now = System.currentTimeMillis()
                    dao.updateLastTime(link, now)
                    existingRecord.copy(lastTime = now)
                } else {
                    // 新记录：首次阅读，写入完整数据
                    val now = System.currentTimeMillis()
                    val newRecord = ReadHistoryEntity(
                        link = link,
                        title = title,
                        time = now,
                        lastTime = now,
                        percent = (percent.coerceIn(0f, 1f) * ReadHistoryEntity.MAX_PERCENT).toInt()
                    )
                    dao.insert(newRecord)
                    newRecord
                }
            }
            // 写入后裁剪，保证历史记录不超过上限（不影响主流程，忽略裁剪失败）
            trimHistoryToMaxCount()
            result
        }
    }

    /**
     * 更新指定文章的阅读进度（进度仅能前进，不能后退）。
     *
     * 事务内执行更新操作并返回最新记录，保证读写一致性。
     * DAO 的 [updateReadProgress] 已包含 `percent < :percentInt` 条件，防止进度倒退。
     *
     * @param link     文章链接
     * @param percent  新的阅读进度（0.0 ~ 1.0 的浮点数，超出范围会被裁剪）
     * @param lastTime 最近阅读时间戳（毫秒），默认为当前时间
     * @return [Result.success] 携带更新后的 [ReadHistoryEntity]；记录不存在或异常时返回 [Result.failure]
     */
    suspend fun updateReadProgress(
        link: String, percent: Float, lastTime: Long = System.currentTimeMillis()
    ): Result<ReadHistoryEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val percentInt = (percent.coerceIn(0f, 1f) * ReadHistoryEntity.MAX_PERCENT).toInt()
            DroidLabDb.instance.withTransaction {
                dao.updateReadProgress(link, percentInt, lastTime)
                // 返回最新记录，若不存在则抛异常（由 runCatching 捕获）
                dao.findByLink(link) ?: error("阅读历史记录不存在，link: $link")
            }
        }
    }

    /**
     * 更新指定文章的标题。
     *
     * 适用于服务端文章标题更新后，同步刷新本地历史记录标题的场景。
     *
     * @param link  文章链接
     * @param title 新标题
     * @return [Result.success] 携带更新后的 [ReadHistoryEntity]；记录不存在或异常时返回 [Result.failure]
     */
    suspend fun updateArticleTitle(link: String, title: String): Result<ReadHistoryEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                DroidLabDb.instance.withTransaction {
                    dao.updateTitle(link, title)
                    dao.findByLink(link) ?: error("阅读历史记录不存在，link: $link")
                }
            }
        }

    /**
     * 根据链接删除指定阅读历史记录。
     *
     * @param link 文章链接
     * @return [Result.success] 表示删除成功；数据库异常时返回 [Result.failure]
     */
    suspend fun removeHistory(link: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { dao.delete(link) }
    }

    /**
     * 清空所有阅读历史记录。
     *
     * @return [Result.success] 表示清空成功；数据库异常时返回 [Result.failure]
     */
    suspend fun removeAllHistory(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { dao.deleteAll() }
    }

    // ─────────────────────────── 一次性查询 ───────────────────────────

    /**
     * 分页查询阅读历史列表，按最近阅读时间倒序排列（一次性查询）。
     *
     * @param offset 分页偏移量（首页传 0）
     * @param count  每页数量
     * @return [Result.success] 携带历史记录列表；数据库异常时返回 [Result.failure]
     */
    suspend fun getPagedHistory(offset: Int, count: Int): Result<List<ReadHistoryEntity>> =
        withContext(Dispatchers.IO) {
            runCatching { dao.findPaged(offset, count) }
        }

    /**
     * 根据链接列表批量查询阅读历史（一次性查询）。
     * 常用于列表页批量标记哪些文章已读。
     *
     * @param links 文章链接列表
     * @return [Result.success] 携带匹配的历史记录列表；异常时返回 [Result.failure]
     */
    suspend fun getHistoryByLinks(links: List<String>): Result<List<ReadHistoryEntity>> =
        withContext(Dispatchers.IO) {
            runCatching { dao.findByLinks(links) }
        }

    // ─────────────────────────── Flow 实时监听 ───────────────────────────

    /**
     * 以 [Flow] 形式实时监听阅读历史列表，数据库变化时自动推送最新数据。
     * 适合在 ViewModel 中通过 [stateIn] 转换为 StateFlow 供 UI 观察。
     *
     * 已配置 [flowOn(Dispatchers.IO)] 确保数据库查询在 IO 线程执行，
     * 并通过 [catch] 捕获异常，发射空列表作为降级处理。
     *
     * @param offset 分页偏移量
     * @param count  每页数量
     */
    fun observePagedHistory(offset: Int, count: Int): Flow<List<ReadHistoryEntity>> =
        dao.observePaged(offset, count).catch { emit(emptyList()) }.flowOn(Dispatchers.IO)

    /**
     * 以 [Flow] 形式实时监听指定链接列表对应的阅读历史。
     * 适合在文章列表页实时标记已读状态。
     *
     * @param links 文章链接列表
     */
    fun observeHistoryByLinks(links: List<String>): Flow<List<ReadHistoryEntity>> =
        dao.observeByLinks(links).catch { emit(emptyList()) }.flowOn(Dispatchers.IO)

    // ─────────────────────────── 私有工具 ───────────────────────────

    /**
     * 裁剪历史记录，删除超出最大保留数量的旧记录。
     *
     * 在 [addOrUpdateHistory] 成功后自动调用，保证历史记录总量不超过 [ConfigConstant.READ_RECORD_MAX_COUNT]。
     * 使用 [runCatching] 静默处理裁剪失败，不影响主业务流程。
     */
    private suspend fun trimHistoryToMaxCount() {
        runCatching {
            dao.trimToMaxCount(1000)
        }
    }
}