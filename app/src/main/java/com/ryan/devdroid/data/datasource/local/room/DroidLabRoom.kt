package com.ryan.devdroid.data.datasource.local.room

import androidx.room.Database
import androidx.room.RoomDatabase
import com.ryan.devdroid.data.datasource.local.room.dao.BannerDao
import com.ryan.devdroid.data.datasource.local.room.dao.BookDao
import com.ryan.devdroid.data.datasource.local.room.dao.BookmarkDao
import com.ryan.devdroid.data.datasource.local.room.dao.ReadHistoryDao
import com.ryan.devdroid.data.datasource.local.room.dao.ReadingRecordDao
import com.ryan.devdroid.model.entity.BannerEntity
import com.ryan.devdroid.model.entity.BookEntity
import com.ryan.devdroid.model.entity.BookmarkEntity
import com.ryan.devdroid.model.entity.ReadHistoryEntity
import com.ryan.devdroid.model.entity.ReadingRecordEntity

/**
 * Room 数据库抽象类
 *
 * 声明数据库包含的实体表和版本号，并提供各 DAO 的访问入口。
 * 实例由 Room 框架自动生成，通过 [DroidLabDb.instance] 获取全局单例。
 *
 * 版本升级：
 *  - v1 → v2：ReadHistoryEntity 新增 percent、lastTime 字段（见 Migration_1_2）
 */
@Database(
    entities = [BookmarkEntity::class, ReadHistoryEntity::class, BannerEntity::class,BookEntity::class, ReadingRecordEntity::class],
    version = DroidLabRoom.VERSION,
    exportSchema = false,
)
abstract class DroidLabRoom : RoomDatabase() {

    companion object {
        /** 数据库文件名 */
        const val NAME = "droidlab_db"

        /** 当前数据库版本号，升级时需同步新增对应 Migration */
        const val VERSION = 1
    }
    

    abstract fun bookDao(): BookDao

    /** 书签 DAO，提供书签的增删查操作 */
    abstract fun bookmarkDao(): BookmarkDao

    /** 阅读历史 DAO，提供阅读记录的增删改查操作 */
    abstract fun readHistoryDao(): ReadHistoryDao

    abstract fun bannerDao(): BannerDao
    
    abstract fun readingRecordDao(): ReadingRecordDao

}