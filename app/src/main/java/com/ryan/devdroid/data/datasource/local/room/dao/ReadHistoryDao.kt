package com.ryan.devdroid.data.datasource.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ryan.devdroid.model.entity.ReadHistoryEntity
import kotlinx.coroutines.flow.Flow

/**
 * 阅读历史数据访问对象（DAO）
 *
 * 所有方法均为 suspend 函数或返回 [Flow]，必须在协程上下文中调用。
 *
 * [Flow] 方法会在数据库对应表发生变化时自动发射新数据，
 * 适合在 UI 层通过 collectAsState / observe 实时响应数据变化，无需手动刷新。
 */
@Dao
interface ReadHistoryDao {

    /**
     * 插入一条阅读历史记录。
     * 使用 [OnConflictStrategy.ABORT]：若主键（link）已存在则中止，
     * 由业务层（Repository）负责判断是插入新记录还是更新已有记录。
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(vararg history: ReadHistoryEntity)

    /**
     * 更新指定链接的最近阅读时间（仅在时间发生变化时执行，避免无效写操作）。
     * @param link     文章链接
     * @param lastTime 新的阅读时间戳（毫秒）
     */
    @Query("UPDATE ReadHistoryEntity SET lastTime = :lastTime WHERE (link = :link AND lastTime != :lastTime)")
    suspend fun updateLastTime(link: String, lastTime: Long)

    /**
     * 更新指定链接的文章标题（仅在标题发生变化时执行）。
     * 文章标题可能在服务端更新，需同步本地缓存。
     * @param link  文章链接
     * @param title 新标题
     */
    @Query("UPDATE ReadHistoryEntity SET title = :title WHERE (link = :link AND title != :title)")
    suspend fun updateTitle(link: String, title: String)

    /**
     * 更新指定链接的阅读进度和最近阅读时间（仅在进度有所提升时执行，防止进度倒退）。
     * @param link       文章链接
     * @param percentInt 新的整型进度（0 ~ [ReadHistoryEntity.MAX_PERCENT]）
     * @param lastTime   最近阅读时间戳（毫秒）
     */
    @Query("UPDATE ReadHistoryEntity SET lastTime = :lastTime, percent = :percentInt WHERE (link = :link AND percent < :percentInt)")
    suspend fun updateReadProgress(link: String, percentInt: Int, lastTime: Long)

    /**
     * 根据链接查询单条阅读历史记录。
     * @param link 文章链接
     * @return 对应的阅读历史记录，不存在时返回 null
     */
    @Query("SELECT * FROM ReadHistoryEntity WHERE link = :link")
    suspend fun findByLink(link: String): ReadHistoryEntity?

    /**
     * 根据链接删除指定阅读历史记录。
     * @param link 文章链接
     */
    @Query("DELETE FROM ReadHistoryEntity WHERE link = :link")
    suspend fun delete(link: String)

    /** 清空所有阅读历史记录 */
    @Query("DELETE FROM ReadHistoryEntity")
    suspend fun deleteAll()

    /**
     * 分页查询阅读历史列表，按最近阅读时间倒序排列。
     * @param offset 分页偏移量（从第几条开始）
     * @param count  每页数量
     */
    @Query("SELECT * FROM ReadHistoryEntity ORDER BY lastTime DESC LIMIT (:offset), (:count)")
    suspend fun findPaged(offset: Int, count: Int): List<ReadHistoryEntity>

    /**
     * 以 [Flow] 形式分页查询阅读历史列表，数据库变化时自动推送新列表。
     * @param offset 分页偏移量
     * @param count  每页数量
     */
    @Query("SELECT * FROM ReadHistoryEntity ORDER BY lastTime DESC LIMIT (:offset), (:count)")
    fun observePaged(offset: Int, count: Int): Flow<List<ReadHistoryEntity>>

    /**
     * 根据链接列表批量查询阅读历史，按最近阅读时间倒序排列。
     * 常用于首页/列表页批量检查哪些文章已读。
     * @param links 文章链接列表
     */
    @Query("SELECT * FROM ReadHistoryEntity WHERE link IN (:links) ORDER BY lastTime DESC")
    suspend fun findByLinks(links: List<String>): List<ReadHistoryEntity>

    /**
     * 以 [Flow] 形式监听阅读历史列表变化。
     * @param links 文章链接列表
     */
    @Query("SELECT * FROM ReadHistoryEntity WHERE link IN (:links) ORDER BY lastTime DESC")
    fun observeByLinks(links: List<String>): Flow<List<ReadHistoryEntity>>

    /**
     * 删除超出最大保留数量的旧记录，仅保留最近 [maxCount] 条（按最近阅读时间排序）。
     * 在每次新增记录后调用，防止历史记录无限增长。
     * @param maxCount 最多保留的记录数量
     */
    @Query(
        """DELETE FROM ReadHistoryEntity WHERE link NOT IN 
        (SELECT link FROM ReadHistoryEntity ORDER BY lastTime DESC LIMIT 0, :maxCount)"""
    )
    suspend fun trimToMaxCount(maxCount: Int)
}