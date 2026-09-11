package com.ryan.devdroid.data.local.room

import androidx.room.Room
import com.ryan.wanandroid.common.utils.AppContextHolder


object DroidDb {
    private var database: DroidRoom? = null
    
    fun db(): DroidRoom{
        if (database?.isOpen == true) return database!!
        database = Room.databaseBuilder(
            AppContextHolder.applicationContext, DroidRoom::class.java, DroidRoom.DATABASE_NAME
        ).build()
        return database!!
    
    }
}