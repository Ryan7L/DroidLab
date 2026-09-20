package com.ryan.wanandroid.data.repository

import androidx.room.withTransaction
import com.ryan.wanandroid.data.local.WanDb
import com.ryan.wanandroid.data.local.dao.ReadingRecordDao
import com.ryan.wanandroid.data.local.entity.ReadingRecordEntity
import com.ryan.wanandroid.data.mapper.toModel
import com.ryan.wanandroid.data.mapper.toStoredPercent
import com.ryan.wanandroid.domain.model.ReadingRecordModel
import com.ryan.wanandroid.config.Config

class ReadingRecordRepository(private val dao: ReadingRecordDao) : BaseRepository() {
    
    suspend fun getReadingRecordList(urls: List<String>) = executeLocal {
        dao.findByUrls(urls).map { it.toModel() }
    }
    
    suspend fun getReadingRecordPage(offset: Int, count: Int) = executeLocal {
        dao.findAll(offset, count).map { it.toModel() }
    }
    
    /**
     * 新增/打开一次阅读记录。
     * - 已存在：只刷新 title + lastTime，不动 percent，避免把已读进度重置。
     * - 不存在：插入新记录，percent 取本次传入的初始值。
     * 用 withTransaction 包住"先查再写"，避免并发下同一个 url 被重复插入。
     */
    suspend fun addReadingRecord(
        url: String, title: String, percent: Float
    ): Result<ReadingRecordModel> {
        val result = executeLocal {
            WanDb.db().withTransaction {
                val now = System.currentTimeMillis()
                val existing = dao.findByUrl(url)
                if (existing != null) {
                    dao.updateTitleAndTouch(url, title, now)
                    existing.copy(title = title, lastTime = now)
                } else {
                    val entity = ReadingRecordEntity(
                        url = url,
                        title = title,
                        time = now,
                        lastTime = now,
                        percent = percent.toStoredPercent()
                    )
                    dao.insert(entity)
                    entity
                }
            }.toModel()
        }
        // 裁剪超额记录是收尾动作，失败不应该影响本次新增结果，所以不合并进上面的 Result
        if (result.isSuccess) trimIfExceedsMaxCount()
        return result
    }
    
    suspend fun updateTitle(url: String, title: String) = executeLocal {
        WanDb.db().withTransaction {
            dao.updateTitleAndTouch(url, title, System.currentTimeMillis())
            dao.findByUrl(url)
        }?.toModel()
    }
    
    /**
     * 更新阅读进度，只有新进度比已存进度更靠后才会真正写入
     * （见 Dao.updatePercentIfGreater 的 WHERE 条件）。
     */
    suspend fun updatePercent(url: String, percent: Float) = executeLocal {
        WanDb.db().withTransaction {
            dao.updatePercentIfGreater(url, percent.toStoredPercent(), System.currentTimeMillis())
            dao.findByUrl(url)
        }?.toModel()
    }
    
    suspend fun remove(url: String) = executeLocal {
        dao.delete(url)
    }
    
    suspend fun removeAll() = executeLocal {
        dao.deleteAll()
    }
    
    private suspend fun trimIfExceedsMaxCount() {
        executeLocal {
            dao.deleteIfExceedsMaxCount(Config.READ_RECORD_MAX_COUNT)
        }
    }
}