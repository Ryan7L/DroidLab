package com.ryan.devdroid.data.local.room

import androidx.room.Room
import com.ryan.wanandroid.common.utils.AppContextHolder


object DevDroidDb {
    private var database: DevDroidRoom? = null
    
    fun db(): DevDroidRoom{
        if (database?.isOpen == true) return database!!
        database = Room.databaseBuilder(
            AppContextHolder.applicationContext, DevDroidRoom::class.java, DevDroidRoom.DATABASE_NAME
        ).build()
        return database!!
    
    }
}