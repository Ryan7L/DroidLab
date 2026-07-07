package com.ryan.devdroid.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.ryan.devdroid.data.local.dao.BookmarkDao
import com.ryan.devdroid.data.local.dao.ReadingRecordDao
import com.ryan.devdroid.data.local.entity.BookmarkEntity
import com.ryan.devdroid.data.local.entity.ReadingRecordEntity

@Database(
    entities = [BookmarkEntity::class, ReadingRecordEntity::class], version = WanRoom.WAN_ROOM_VERSION, exportSchema = false

)
abstract class WanRoom : RoomDatabase() {
    companion object {
        const val WAN_ROOM_NAME = "wan_db"
        const val WAN_ROOM_VERSION = 1
    }
    
    abstract fun bookmarkDao(): BookmarkDao
    
    abstract fun readingRecordDao(): ReadingRecordDao
    
}
