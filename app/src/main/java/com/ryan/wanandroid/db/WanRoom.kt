package com.ryan.wanandroid.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.ryan.wanandroid.db.dao.ReadLaterDao
import com.ryan.wanandroid.db.dao.ReadRecordDao
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.db.model.ReadRecordModel

/**
 * @author CuiZhen
 * @date 2020/3/21
 */
@Database(
        entities = [
            ReadLaterModel::class,
            ReadRecordModel::class
        ],
        version = WanRoom.VERSION,
        exportSchema = false,
)
abstract class WanRoom : RoomDatabase() {
    companion object {
        const val NAME = "wan_db"
        const val VERSION = 2
    }

    abstract fun readLaterDao(): ReadLaterDao
    abstract fun readRecordDao(): ReadRecordDao
}