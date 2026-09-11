package com.ryan.devdroid.data.local.room

import androidx.room.Database
import androidx.room.RoomDatabase
import com.ryan.devdroid.data.local.room.dao.DevHostRuleDao
import com.ryan.devdroid.data.local.room.entity.HostRuleEntity

@Database(
    entities = [HostRuleEntity::class], version = DevDroidRoom.DB_VERSION, exportSchema = false
)
abstract class DevDroidRoom: RoomDatabase() {
    companion object{
        const val DATABASE_NAME = "droid_db"
        const val DB_VERSION = 1
    }
    
    abstract fun hostRuleDao(): DevHostRuleDao
}