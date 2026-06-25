package com.ryan.wanandroid.repository

import com.ryan.devdroid.data.datasource.local.room.DroidLabDb
import com.ryan.devdroid.data.datasource.local.room.dao.ReadingRecordDao
import com.ryan.devdroid.model.entity.ReadingRecordEntity
import com.ryan.devdroid.model.entity.ReadingType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 阅读记录 Repository（纯本地数据库）
 *
 * 负责封装 [ReadingRecordDao] 的操作，对外屏蔽以下细节：
 * - 进度的 Float（0f~1f）与 Int（0~10000）之间的转换
 * - 插入新记录后的历史数量裁剪
 * - [ReadingRecordEntity.createdTime] 的首次写入保护
 *
 * ## 进度单位说明
 * - **对外（Repository 方法参数）**：`Float`，范围 0f ~ 1f（如 0.35f 表示 35%）
 * - **对内（Room 存储）**：`Int`，范围 0 ~ 10000（如 3500 表示 35%）
 * - 转换由私有方法 [Float.toStoredPercent] 和 [Int.toProgressFloat] 处理
 *
 * @param dao              阅读记录 DAO
 * @param maxHistoryCount  最大保留历史条数，超出时自动删除最旧的记录，默认 200
 */
class ReadingRecordRepo(
    private val dao: ReadingRecordDao = DroidLabDb.instance.readingRecordDao(),
    private val maxHistoryCount: Int = 200
) {

    // region 写入

    /**
     * 新增或更新阅读记录。
     *
     * - 若该 [link] 已存在记录：只更新 [percent] 和 [ReadingRecordEntity.lastReadTime]，
     *   保留 [ReadingRecordEntity.createdTime]（首次阅读时间不应被覆盖）
     * - 若该 [link] 不存在记录（首次阅读）：插入完整的新记录，
     *   并在插入后检查总数，超出 [maxHistoryCount] 时自动裁剪最旧的记录
     *
     * @param link    文章链接（主键）
     * @param title   文章标题（冗余字段，避免查询时 join，提高列表性能）
     * @param percent 当前阅读进度，范围 0f ~ 1f
     * @param type    阅读类型，默认为 [ReadingType.ARTICLE]
     */
    suspend fun addOrUpdateHistory(
        link: String,
        title: String,
        percent: Float,
        type: ReadingType = ReadingType.ARTICLE
    ): Result<ReadingRecordEntity> {
        return runCatching {
            
            val now = System.currentTimeMillis()
            val storedPercent = percent.toStoredPercent()
            
            val entity = if (dao.exists(link)) {
                
                dao.updateProgress(
                    link = link,
                    percent = storedPercent,
                    lastReadTime = now
                )
                
                // 更新后重新查询最新数据
                dao.getByLink(link)
                
            } else {
                
                val newEntity = ReadingRecordEntity(
                    link = link,
                    title = title,
                    createdTime = now,
                    lastReadTime = now,
                    percent = storedPercent,
                    type = type
                )
                
                dao.insert(newEntity)
                
                dao.deleteExceedingMax(type, maxHistoryCount)
                
                newEntity
            }
            
            entity ?: throw IllegalStateException("Failed to load record")
            
        }
    }

    /**
     * 更新已有记录的阅读进度和最近阅读时间。
     *
     * 与 [addOrUpdateHistory] 的区别：
     * - 该方法不检查记录是否存在，若 [link] 不存在则 SQL 影响行数为 0，静默忽略
     * - 适用于阅读过程中的高频进度上报（如每滑动一屏上报一次），
     *   此时记录必然已由 [addOrUpdateHistory] 创建
     * - 允许外部传入 [lastTime]，便于测试或同步历史数据时指定时间
     *
     * @param link     文章链接（主键）
     * @param percent  当前阅读进度，范围 0f ~ 1f
     * @param lastTime 本次阅读的时间戳（毫秒），默认为当前时间
     */
    suspend fun updateReadProgress(
        link: String,
        percent: Float,
        lastTime: Long = System.currentTimeMillis()
    ): Result<ReadingRecordEntity> {
        return runCatching {
            
            val updatedRows = dao.updateProgress(
                link = link,
                percent = percent.toStoredPercent(),
                lastReadTime = lastTime
            )
            
            // 没更新到（说明记录不存在）
            if (updatedRows == 0) {
                throw IllegalStateException("Record not found for link: $link")
            }
            
            // 查询最新数据返回
            dao.getByLink(link)
                ?: throw IllegalStateException("Failed to load updated record")
        }
    }

    /**
     * 更新已有记录的标题。
     *
     * 适用于文章标题在网络侧发生变更后，同步更新本地缓存的场景。
     * 若 [link] 不存在则静默忽略。
     *
     * @param link  文章链接（主键）
     * @param title 新的文章标题
     */
    suspend fun updateTitle(
        link: String,
        title: String
    ): Result<ReadingRecordEntity> {
        return runCatching {
            
            val updatedRows =  dao.updateTitle(
                link = link,
                title = title
            )
            
            // 没更新到任何数据（link 不存在）
            if (updatedRows == 0) {
                throw IllegalStateException("Record not found for link: $link")
            }
            // 返回最新数据
            dao.getByLink(link)
                ?: throw IllegalStateException("Failed to load updated record")
        }
    }

    // endregion


    // region 删除

    /**
     * 删除单条阅读历史。
     *
     * 适用于用户在历史列表中手动删除某条记录的场景。
     *
     * @param link 文章链接（主键）
     */
    suspend fun remove(link: String) = dao.deleteByLink(link)

    /**
     * 清空所有阅读历史。
     *
     * 适用于用户在设置页执行"清除全部历史"的场景。
     * 建议调用前在业务层弹出二次确认对话框。
     */
    suspend fun removeAll() = dao.deleteAll()

    // endregion


    // region 查询

    /**
     * 分页获取阅读历史，按最近阅读时间倒序排列。
     *
     * 使用 OFFSET/LIMIT 实现分页，适用于历史列表的上拉加载更多场景。
     *
     * @param offset 跳过的记录数（第一页传 0，第二页传 [count]，以此类推）
     * @param count  本页返回的最大记录数
     * @return 对应页的阅读记录列表
     */
    suspend fun getReadRecord(offset: Int, count: Int): List<ReadingRecordEntity> =
        dao.getByPage(offset = offset, count = count)
    /**
     * 实时监听分页阅读历史，按最近阅读时间倒序排列。
     *
     * 与 [getReadRecord] 的区别：
     * 返回 [Flow]，当数据库发生变化时（新增、更新、删除）会自动重新发射最新数据，
     * 适用于历史列表页需要实时反映变化的场景（如删除某条记录后列表自动刷新）。
     *
     * ## 注意
     * Room 的 Flow 查询是全表监听，即便变化的记录不在当前分页范围内，
     * 也会触发重新发射。此处使用 [distinctUntilChanged] 过滤内容相同的重复发射，
     * 避免 UI 进行不必要的刷新。
     *
     * @param offset 跳过的记录数（第一页传 0，第二页传 [count]，以此类推）
     * @param count  本页返回的最大记录数
     * @return 对应页的阅读记录 [Flow]，数据变化时自动发射
     */
    fun observeReadRecord(offset: Int, count: Int): Flow<List<ReadingRecordEntity>> =
        dao.observeByPage(offset = offset, count = count)
            .distinctUntilChanged()
    

    /**
     * 批量获取指定链接的阅读记录。
     *
     * 适用于文章列表页需要一次性查询多篇文章阅读进度的场景，
     * 避免逐条查询造成的 N+1 问题。
     * 若需要实时监听进度变化，请使用 [observeByLinks]。
     *
     * @param links 文章链接集合
     * @return 对应的阅读记录列表（未读的文章不会出现在结果中）
     */
    suspend fun getReadRecordByLinks(links: List<String>): List<ReadingRecordEntity> =
        dao.getByLinks(links)

    /**
     * 实时监听指定链接集合的阅读进度变化。
     *
     * 与 [getReadRecordByLinks] 的区别：
     * 返回 [Flow]，当任意一条记录的进度更新时，会自动重新发射最新数据。
     * 适用于文章列表页需要实时反映阅读进度（如用户读完一篇返回列表）的场景。
     *
     * @param links 文章链接集合
     * @return 对应记录的 [Flow]，进度变化时自动发射
     */
    fun observeByLinks(links: List<String>): Flow<List<ReadingRecordEntity>> =
        dao.observeByLinks(links)

    // endregion


    // region 私有工具

    /**
     * 将 0f~1f 的进度转换为 Room 存储使用的 0~10000 整型。
     *
     * 先 coerceIn 保证不越界，再乘以 [ReadingRecordEntity.MAX_PERCENT] 并取整。
     * 使用整型存储的原因：避免浮点精度问题，方便数据库索引和比较。
     */
    private fun Float.toStoredPercent(): Int =
        (this.coerceIn(0f, 1f) * ReadingRecordEntity.MAX_PERCENT).toInt()

    /**
     * 将 Room 存储的 0~10000 整型转换为 0f~1f 的进度浮点。
     *
     * 对外暴露时使用，coerceIn 防止脏数据越界。
     */
    private fun Int.toProgressFloat(): Float =
        (this.toFloat() / ReadingRecordEntity.MAX_PERCENT).coerceIn(0f, 1f)

    // endregion
    
    suspend fun getCount(): Int = dao.getCount()
}