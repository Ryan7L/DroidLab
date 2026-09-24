package com.ryan.wanandroid.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ryan.wanandroid.data.local.entity.ReadingRecordEntity

@Dao
interface ReadingRecordDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ReadingRecordEntity)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ReadingRecordEntity>)
    
    /** 更新标题的同时打卡"最近阅读时间"，合并成一条 SQL，减少一次往返 */
    @Query("UPDATE ReadingRecordEntity SET title = :title, lastTime = :lastTime WHERE url = :url")
    suspend fun updateTitleAndTouch(url: String, title: String, lastTime: Long)
    
    /** 只在新进度比已存进度更靠后时才更新，避免"回看前面章节"把进度打回去 */
    @Query(
        """
        UPDATE ReadingRecordEntity
        SET percent = :percent, lastTime = :lastTime
        WHERE url = :url AND percent < :percent
        """
    )
    suspend fun updatePercentIfGreater(url: String, percent: Int, lastTime: Long)
    
    @Query("SELECT * FROM ReadingRecordEntity WHERE url = :url")
    suspend fun findByUrl(url: String): ReadingRecordEntity?
    
    @Query("DELETE FROM ReadingRecordEntity WHERE url = :url")
    suspend fun delete(url: String)
    
    @Query("DELETE FROM ReadingRecordEntity")
    suspend fun deleteAll()
    
    @Query("SELECT * FROM ReadingRecordEntity ORDER BY lastTime DESC LIMIT :count OFFSET :offset")
    suspend fun findAll(offset: Int, count: Int): List<ReadingRecordEntity>
    
    @Query("SELECT * FROM ReadingRecordEntity WHERE url IN (:urls) ORDER BY lastTime DESC")
    suspend fun findByUrls(urls: List<String>): List<ReadingRecordEntity>
    
    @Query(
        """
        DELETE FROM ReadingRecordEntity WHERE url NOT IN
        (SELECT url FROM ReadingRecordEntity ORDER BY lastTime DESC LIMIT :maxCount)
        """
    )
    suspend fun deleteIfExceedsMaxCount(maxCount: Int)
}