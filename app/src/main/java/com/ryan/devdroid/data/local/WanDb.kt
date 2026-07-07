package com.ryan.devdroid.data.local

import androidx.room.Room
import com.ryan.devdroid.common.utils.AppContextHolder

object WanDb {
    private var database: WanRoom? = null
    fun db(): WanRoom {
        if (database?.isOpen == true) return database!!
        database = Room.databaseBuilder(
            AppContextHolder.applicationContext, WanRoom::class.java, WanRoom.WAN_ROOM_NAME
        ).build()
        return database!!
    }
}