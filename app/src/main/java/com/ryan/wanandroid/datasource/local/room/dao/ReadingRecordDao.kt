package com.ryan.wanandroid.datasource.local.room.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ryan.wanandroid.model.entity.ReadingRecordEntity
import com.ryan.wanandroid.model.entity.ReadingType
import kotlinx.coroutines.flow.Flow

/**
 * 阅读记录 DAO
 *
 * 负责 [ReadingRecordEntity] 的增删改查操作。
 *
 * ## 方法命名规范
 * - `observe` 前缀：返回 [Flow]，适用于需要实时刷新的 UI 层订阅
 * - `get` 前缀：`suspend` 函数，适用于一次性取数据（统计、导出、初始化等）
 *
 * ## 注意事项
 * - 所有方法均为挂起函数或返回 [Flow]，禁止在主线程直接调用
 * - [deleteExceedingMax] 使用子查询实现，原因见方法注释
 */
@Dao
interface ReadingRecordDao {
    
    // region 插入 / 更新
    
    /**
     * 插入一条阅读记录。
     *
     * 若该 [ReadingRecordEntity.link] 已存在，则整条记录会被替换（[OnConflictStrategy.REPLACE]）。
     * 适用于首次进入文章时创建记录，或从外部同步数据时覆盖写入。
     *
     * @param entity 要插入的阅读记录实体
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ReadingRecordEntity)
    
    /**
     * 批量插入或替换阅读记录。
     *
     * 与 [insert] 相同，主键冲突时替换整条记录。
     * 适用于数据迁移、批量恢复备份等场景。
     *
     * @param entities 要插入的阅读记录实体列表
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ReadingRecordEntity>)
    
    /**
     * 更新指定文章的阅读进度和最近阅读时间。
     *
     * 使用 `@Query` 而非 `@Update` 的原因：
     * `@Update` 需要传入完整的 [ReadingRecordEntity] 对象，而更新进度时
     * 只有 [ReadingRecordEntity.percent] 和 [ReadingRecordEntity.lastReadTime] 发生变化，
     * 使用精确的 SQL 更新可以避免意外覆盖其他字段（如 [ReadingRecordEntity.createdTime]）。
     *
     * @param link         文章链接，作为 WHERE 条件定位记录（主键）
     * @param percent      新的阅读进度，范围 [ReadingRecordEntity.MIN_PERCENT] ~ [ReadingRecordEntity.MAX_PERCENT]
     * @param lastReadTime 本次阅读的时间戳（毫秒），用于排序和展示
     */
    @Query(
        """
    UPDATE reading_record
    SET percent = :percent,
        lastReadTime = :lastReadTime
    WHERE link = :link
"""
    )
    suspend fun updateProgress(
        link: String, percent: Int, lastReadTime: Long
    ): Int
    
    // endregion
    
    
    // region 查询（Flow）
    /**
     * 分页监听阅读记录，按最近阅读时间倒序排列。
     *
     * 与 [getByPage] 的区别：
     * 返回 [Flow]，当数据库发生变化时（新增、更新、删除）会自动重新发射，
     * 适用于历史列表页需要实时反映变化的场景（如删除某条记录后列表自动刷新）。
     *
     * 注意：Room 的 Flow 查询是全表监听，即便变化的记录不在当前页，
     * 也会触发重新发射。如对性能敏感，可在 Repository 层配合 [distinctUntilChanged] 过滤无效发射。
     *
     * @param offset 跳过的记录数（第一页传 0，第二页传 [count]，以此类推）
     * @param count  本页返回的最大记录数
     * @return 对应页的阅读记录 [Flow]，数据变化时自动发射
     */
    @Query("SELECT * FROM reading_record ORDER BY lastReadTime DESC LIMIT :count OFFSET :offset")
    fun observeByPage(offset: Int, count: Int): Flow<List<ReadingRecordEntity>>
    
    /**
     * 观察所有阅读记录，按最近阅读时间倒序排列。
     *
     * 返回 [Flow] 意味着当数据库发生变化时，UI 层会自动收到最新数据，
     * 无需手动刷新。适用于阅读历史列表页面。
     *
     * @return 所有阅读记录的 [Flow]，按 [ReadingRecordEntity.lastReadTime] 降序
     */
    @Query("SELECT * FROM reading_record ORDER BY lastReadTime DESC")
    fun observeAll(): Flow<List<ReadingRecordEntity>>
    
    /**
     * 按类型观察阅读记录，按最近阅读时间倒序排列。
     *
     * 适用于需要分 Tab 展示不同内容类型（书籍章节 / 文章）的场景。
     *
     * @param type 阅读类型，见 [ReadingType]
     * @return 对应类型的阅读记录 [Flow]，按 [ReadingRecordEntity.lastReadTime] 降序
     */
    @Query("SELECT * FROM reading_record WHERE type = :type ORDER BY lastReadTime DESC")
    fun observeByType(type: ReadingType): Flow<List<ReadingRecordEntity>>
    
    /**
     * 观察单条阅读记录。
     *
     * 适用于阅读页面实时同步进度条、进度百分比等 UI 状态。
     * 当该记录的进度被其他地方更新时（如后台同步），UI 会自动响应。
     *
     * @param link 文章链接（主键）
     * @return 对应记录的 [Flow]，若记录不存在则发射 null
     */
    @Query("SELECT * FROM reading_record WHERE link = :link LIMIT 1")
    fun observeByLink(link: String): Flow<ReadingRecordEntity?>
    
    /**
     * 观察已读完的记录，按最近阅读时间倒序排列。
     *
     * 判断条件：[ReadingRecordEntity.percent] >= [ReadingRecordEntity.MAX_PERCENT]，
     * 与 [ReadingRecordEntity.isFinished] 的逻辑保持一致。
     *
     * @return 已读完记录的 [Flow]，按 [ReadingRecordEntity.lastReadTime] 降序
     */
    @Query("SELECT * FROM reading_record WHERE percent >= ${ReadingRecordEntity.MAX_PERCENT} ORDER BY lastReadTime DESC")
    fun observeFinished(): Flow<List<ReadingRecordEntity>>
    
    /**
     * 观察未读完的记录，按最近阅读时间倒序排列。
     *
     * 适用于"继续阅读"、"未完成"等筛选场景。
     *
     * @return 未读完记录的 [Flow]，按 [ReadingRecordEntity.lastReadTime] 降序
     */
    @Query("SELECT * FROM reading_record WHERE percent < ${ReadingRecordEntity.MAX_PERCENT} ORDER BY lastReadTime DESC")
    fun observeUnfinished(): Flow<List<ReadingRecordEntity>>
    
    /**
     * 观察多条记录（通过 link 集合），按最近阅读时间倒序排列。
     *
     * 用于文章列表页与本地阅读进度的 Flow 合并：
     * 当列表中任意一条文章的进度更新时，整个列表会自动重新映射。
     * 配合 [Repository] 层的 `combine` 使用，避免 N+1 查询问题。
     *
     * @param links 文章链接集合，通常来自当前页面的文章列表
     * @return 对应记录的 [Flow]，按 [ReadingRecordEntity.lastReadTime] 降序
     */
    @Query("SELECT * FROM reading_record WHERE link IN (:links) ORDER BY lastReadTime DESC")
    fun observeByLinks(links: List<String>): Flow<List<ReadingRecordEntity>>
    
    // endregion
    
    
    // region 查询（一次性）
    
    /**
     * 一次性获取所有阅读记录，按最近阅读时间倒序排列。
     *
     * 与 [observeAll] 的区别：只取一次数据，不会持续监听变化。
     * 适用于数据导出、备份、统计等不需要实时刷新的场景。
     *
     * @return 所有阅读记录列表，按 [ReadingRecordEntity.lastReadTime] 降序
     */
    @Query("SELECT * FROM reading_record ORDER BY lastReadTime DESC")
    suspend fun getAll(): List<ReadingRecordEntity>
    
    /**
     * 一次性按类型获取阅读记录，按最近阅读时间倒序排列。
     *
     * @param type 阅读类型，见 [ReadingType]
     * @return 对应类型的阅读记录列表，按 [ReadingRecordEntity.lastReadTime] 降序
     */
    @Query("SELECT * FROM reading_record WHERE type = :type ORDER BY lastReadTime DESC")
    suspend fun getAllByType(type: ReadingType): List<ReadingRecordEntity>
    
    /**
     * 一次性获取单条阅读记录。
     *
     * 与 [observeByLink] 的区别：只查询一次，不监听后续变化。
     * 适用于进入阅读页前预加载上次进度的场景。
     *
     * @param link 文章链接（主键）
     * @return 对应记录，若不存在则返回 null
     */
    @Query("SELECT * FROM reading_record WHERE link = :link LIMIT 1")
    suspend fun getByLink(link: String): ReadingRecordEntity?
    
    /**
     * 一次性批量获取多条记录（通过 link 集合）。
     *
     * 用于一次性场景下的批量查询，避免 N+1 问题。
     * 若需要实时监听变化，请使用 [observeByLinks]。
     *
     * @param links 文章链接集合
     * @return 对应的阅读记录列表
     */
    @Query("SELECT * FROM reading_record WHERE link IN (:links)")
    suspend fun getByLinks(links: List<String>): List<ReadingRecordEntity>
    
    /**
     * 一次性获取已读完的记录，按最近阅读时间倒序排列。
     *
     * @return 已读完记录列表，按 [ReadingRecordEntity.lastReadTime] 降序
     */
    @Query("SELECT * FROM reading_record WHERE percent >= ${ReadingRecordEntity.MAX_PERCENT} ORDER BY lastReadTime DESC")
    suspend fun getFinished(): List<ReadingRecordEntity>
    
    /**
     * 一次性获取未读完的记录，按最近阅读时间倒序排列。
     *
     * @return 未读完记录列表，按 [ReadingRecordEntity.lastReadTime] 降序
     */
    @Query("SELECT * FROM reading_record WHERE percent < ${ReadingRecordEntity.MAX_PERCENT} ORDER BY lastReadTime DESC")
    suspend fun getUnfinished(): List<ReadingRecordEntity>
    
    /**
     * 获取阅读记录总数。
     *
     * 适用于判断是否需要执行 [deleteExceedingMax]，或在设置页展示记录数量。
     *
     * @return 当前数据库中的记录总条数
     */
    @Query("SELECT COUNT(*) FROM reading_record")
    suspend fun count(): Int
    
    /**
     * 判断某篇文章是否存在阅读记录。
     *
     * 使用 `EXISTS` + `SELECT 1` 而非 `COUNT(*)`，性能更优：
     * 找到第一条匹配记录即返回，无需扫描全表。
     * 适用于进入文章时判断是否需要恢复进度。
     *
     * @param link 文章链接（主键）
     * @return 存在返回 true，否则返回 false
     */
    @Query("SELECT EXISTS(SELECT 1 FROM reading_record WHERE link = :link)")
    suspend fun exists(link: String): Boolean
    
    // endregion
    
    
    // region 删除
    
    /**
     * 删除单条阅读记录。
     *
     * Room 会根据 [ReadingRecordEntity] 的主键 [ReadingRecordEntity.link] 定位并删除记录。
     * 适用于用户在历史列表中手动删除某条记录的场景。
     *
     * @param entity 要删除的实体，必须包含有效的主键
     */
    @Delete
    suspend fun delete(entity: ReadingRecordEntity)
    
    /**
     * 按文章链接删除阅读记录。
     *
     * 与 [delete] 的区别：不需要持有完整的实体对象，只需知道 link 即可。
     * 适用于仅持有链接（如从网络层获取）而无实体对象的场景。
     *
     * @param link 文章链接（主键）
     */
    @Query("DELETE FROM reading_record WHERE link = :link")
    suspend fun deleteByLink(link: String)
    
    /**
     * 删除某个类型下的所有阅读记录。
     *
     * 适用于用户清除某一类历史（如"清除所有书籍记录"）的场景。
     *
     * @param type 要删除的阅读类型，见 [ReadingType]
     */
    @Query("DELETE FROM reading_record WHERE type = :type")
    suspend fun deleteByType(type: ReadingType)
    
    /**
     * 清空所有阅读记录。
     *
     * 适用于用户在设置页执行"清除全部历史"的场景。
     * 调用前建议在业务层弹出二次确认对话框。
     */
    @Query("DELETE FROM reading_record")
    suspend fun deleteAll()
    
    /**
     * 删除超出最大保留数量的旧记录，仅保留最近 [maxCount] 条。
     *
     * ## 为什么不直接用 `DELETE ... LIMIT`
     * SQLite 支持带 LIMIT 的 DELETE，但 Room 默认不开启该编译选项，
     * 直接使用会导致编译期报错，因此改用子查询实现等效逻辑。
     *
     * ## SQL 执行步骤拆解
     * ```sql
     * -- Step 1：找出按时间倒序排列的前 maxCount 条记录的 lastReadTime
     * SELECT lastReadTime FROM reading_record ORDER BY lastReadTime DESC LIMIT :maxCount
     *
     * -- Step 2：取 Step 1 结果中最小的 lastReadTime 作为保留边界
     * SELECT MIN(lastReadTime) FROM (Step 1 的结果)
     *
     * -- Step 3：删除所有早于该边界时间的记录
     * DELETE FROM reading_record WHERE lastReadTime < (Step 2 的结果)
     * ```
     *
     * ## 注意
     * - 若当前记录数 <= [maxCount]，子查询不会找到任何需要删除的记录，SQL 为空操作，安全
     * - 若多条记录的 [ReadingRecordEntity.lastReadTime] 恰好相同且处于边界位置，
     *   这些记录会被全部保留，实际保留数量可能略多于 [maxCount]
     *
     * @param maxCount 最大保留条数，必须 > 0
     */
    @Query(
        """
    DELETE FROM reading_record
    WHERE type = :type
    AND lastReadTime < (
        SELECT MIN(lastReadTime) FROM (
            SELECT lastReadTime
            FROM reading_record
            WHERE type = :type
            ORDER BY lastReadTime DESC
            LIMIT :maxCount
        )
    )
    """
    )
    suspend fun deleteExceedingMax(
        type: ReadingType = ReadingType.ARTICLE, maxCount: Int
    )
    
    /**
     * 分页查询阅读记录，按最近阅读时间倒序排列。
     *
     * @param offset 跳过的记录数
     * @param count  返回的最大记录数
     */
    @Query("SELECT * FROM reading_record ORDER BY lastReadTime DESC LIMIT :count OFFSET :offset")
    suspend fun getByPage(offset: Int, count: Int): List<ReadingRecordEntity>
    
    /**
     * 更新文章标题。
     *
     * @param link  文章链接（主键）
     * @param title 新的文章标题
     */
    @Query(
        """
    UPDATE reading_record
    SET title = :title
    WHERE link = :link
"""
    )
    suspend fun updateTitle(
        link: String, title: String
    
    ): Int
    // endregion
    
    @Query("SELECT COUNT(*) FROM reading_record")
    suspend fun getCount(): Int
}