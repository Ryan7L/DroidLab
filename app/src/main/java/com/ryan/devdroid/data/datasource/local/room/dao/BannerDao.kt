package com.ryan.devdroid.data.datasource.local.room.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ryan.devdroid.model.entity.BannerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BannerDao {

    // 查询全部 Banner，Flow 自动监听数据库变化
    @Query("SELECT * FROM Banner ORDER BY `order` ASC")
    fun getAll(): Flow<List<BannerEntity>>

    // 查询一次，不监听
    @Query("SELECT * FROM Banner ORDER BY `order` ASC")
    suspend fun getAllOnce(): List<BannerEntity>

    // 根据来源查询（官方 / 开发者）
    @Query("SELECT * FROM Banner WHERE source = :source ORDER BY `order` ASC")
    fun getBySource(source: Int): Flow<List<BannerEntity>>

    // 根据 imgUrl 查询单条 Banner
    @Query("SELECT * FROM Banner WHERE imgUrl = :imgUrl LIMIT 1")
    suspend fun getByImgUrl(imgUrl: String): BannerEntity?

    // 插入单条 Banner，重复 imgUrl 会替换
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(banner: BannerEntity)

    // 批量插入 Banner
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<BannerEntity>)

    // 更新 Banner（通过 imgUrl 匹配主键）
    @Update
    suspend fun update(banner: BannerEntity)

    // 删除单条 Banner
    @Delete
    suspend fun delete(banner: BannerEntity)

    // 根据 imgUrl 删除 Banner
    @Query("DELETE FROM Banner WHERE imgUrl = :imgUrl")
    suspend fun deleteByImgUrl(imgUrl: String)

    // 根据来源删除所有 Banner
    @Query("DELETE FROM Banner WHERE source = :source")
    suspend fun deleteBySource(source: Int)

    // 清空整个表
    @Query("DELETE FROM Banner")
    suspend fun clear()

    // 判断表中 Banner 总数
    @Query("SELECT COUNT(*) FROM Banner")
    suspend fun count(): Int
}