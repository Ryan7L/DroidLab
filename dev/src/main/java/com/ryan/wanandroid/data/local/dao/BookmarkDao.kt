package com.ryan.wanandroid.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ryan.wanandroid.data.local.entity.BookmarkEntity

@Dao
interface BookmarkDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll( entity: List<BookmarkEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert( entity: BookmarkEntity)
    
    @Query("DELETE FROM BookmarkEntity WHERE url = :url")
    suspend fun deleteByUrl(url: String)
    
    @Query("DELETE FROM BookmarkEntity")
    suspend fun deleteAll()
    
    @Query("SELECT * FROM BookmarkEntity ORDER BY time DESC LIMIT (:offset), (:count)")
    suspend fun getPageList(offset: Int, count: Int): List<BookmarkEntity>
    
    @Query("SELECT * FROM BookmarkEntity ORDER BY time DESC LIMIT 0, (:count)")
    suspend fun getLatest(count: Int): List<BookmarkEntity>
    
    @Query("SELECT * FROM BookmarkEntity WHERE url = :url")
    suspend fun getBookmarkByUrl(url: String): BookmarkEntity
    
    @Query("SELECT * FROM BookmarkEntity WHERE time > :sinceTime ORDER BY time DESC")
    suspend fun getNewerThan(sinceTime: Long): List<BookmarkEntity>
}