package per.goweii.wanandroid.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import per.goweii.wanandroid.data.local.model.ReadLaterModel

/**
 * @author CuiZhen
 * @date 2020/3/21
 */
@Dao
interface ReadLaterDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vararg mode: ReadLaterModel)

    @Query("DELETE FROM ReadLaterModel WHERE link = :link")
    suspend fun delete(link: String)

    @Query("DELETE FROM ReadLaterModel")
    suspend fun deleteAll()

    @Query("SELECT * FROM ReadLaterModel ORDER BY time DESC LIMIT (:offset), (:count)")
    suspend fun findAll(offset: Int, count: Int): List<ReadLaterModel>

    @Query("SELECT * FROM ReadLaterModel ORDER BY time DESC LIMIT 0, (:count)")
    suspend fun findLately(count: Int): List<ReadLaterModel>

    @Query("SELECT * FROM ReadLaterModel WHERE link = :link")
    suspend fun findByLink(link: String): List<ReadLaterModel>

    @Query("SELECT * FROM ReadLaterModel ORDER BY time DESC")
    fun observeAll(): Flow<List<ReadLaterModel>>

    @Query("SELECT * FROM ReadLaterModel ORDER BY time DESC LIMIT :count")
    fun observeLately(count: Int): Flow<List<ReadLaterModel>>

    @Query("SELECT EXISTS(SELECT 1 FROM ReadLaterModel WHERE link = :link)")
    fun observeExists(link: String): Flow<Boolean>
}