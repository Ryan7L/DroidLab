package com.ryan.devdroid.data.datasource.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ryan.devdroid.model.entity.BookEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(books: List<BookEntity>)

    @Query("SELECT * FROM Book")
    suspend fun getBook(): List<BookEntity>

    @Query("SELECT * FROM Book")
    fun getBookFlow(): Flow<List<BookEntity>>

    @Query("DELETE FROM book WHERE id NOT IN (SELECT id FROM book ORDER BY id DESC LIMIT :limit)")
    suspend fun trimToSize(limit: Int = 20)
}