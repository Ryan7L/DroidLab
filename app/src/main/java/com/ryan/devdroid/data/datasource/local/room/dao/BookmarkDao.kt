package com.ryan.devdroid.data.datasource.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ryan.devdroid.model.entity.BookmarkEntity
import kotlinx.coroutines.flow.Flow

/**
 * 书签数据访问对象（DAO）
 *
 * 所有方法均为 suspend 函数或返回 [Flow]，必须在协程上下文中调用。
 *
 * [Flow] 方法会在数据库对应表发生变化时自动发射新数据，
 * 适合在 UI 层通过 collectAsState / observe 实时响应数据变化，无需手动刷新。
 */
@Dao
interface BookmarkDao {

    /**
     * 插入一条或多条书签。
     * 使用 [OnConflictStrategy.REPLACE]：若主键（link）已存在则覆盖，实现"重复收藏则刷新时间"的效果。
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vararg bookmark: BookmarkEntity)

    /**
     * 根据链接删除指定书签。
     * @param link 要删除的文章链接
     */
    @Query("DELETE FROM BookmarkEntity WHERE link = :link")
    suspend fun delete(link: String)

    /** 清空所有书签 */
    @Query("DELETE FROM BookmarkEntity")
    suspend fun deleteAll()

    /**
     * 分页查询书签列表，按收藏时间倒序排列。
     * @param offset 分页偏移量（从第几条开始）
     * @param count  每页数量
     */
    @Query("SELECT * FROM BookmarkEntity ORDER BY time DESC LIMIT (:offset), (:count)")
    suspend fun findPaged(offset: Int, count: Int): List<BookmarkEntity>

    /**
     * 以 [Flow] 形式分页查询书签列表，数据库变化时自动推送新列表。
     * 适合在 ViewModel 中收集并暴露给 UI 层，实现列表实时刷新。
     * @param offset 分页偏移量
     * @param count  每页数量
     */
    @Query("SELECT * FROM BookmarkEntity ORDER BY time DESC LIMIT (:offset), (:count)")
    fun observePaged(offset: Int, count: Int): Flow<List<BookmarkEntity>>

    /**
     * 查询最近收藏的 [count] 条书签，按收藏时间倒序排列。
     * @param count 查询数量上限
     */
    @Query("SELECT * FROM BookmarkEntity ORDER BY time DESC LIMIT 0, (:count)")
    suspend fun findRecent(count: Int): List<BookmarkEntity>

    /**
     * 以 [Flow] 形式查询最近收藏的 [count] 条书签，数据库变化时自动推送。
     * @param count 查询数量上限
     */
    @Query("SELECT * FROM BookmarkEntity ORDER BY time DESC LIMIT 0, (:count)")
    fun observeRecent(count: Int): Flow<List<BookmarkEntity>>

    /**
     * 根据链接查询书签，用于判断某篇文章是否已收藏。
     * @param link 文章链接
     * @return 匹配的书签列表（正常情况下最多 1 条）
     */
    @Query("SELECT * FROM BookmarkEntity WHERE link = :link")
    suspend fun findByLink(link: String): List<BookmarkEntity>

    /**
     * 以 [Flow] 形式监听指定链接的书签状态，数据库变化时自动推送。
     * 可用于实时更新收藏按钮的选中状态。
     * @param link 文章链接
     */
    @Query("SELECT * FROM BookmarkEntity WHERE link = :link")
    fun observeByLink(link: String): Flow<List<BookmarkEntity>>
}