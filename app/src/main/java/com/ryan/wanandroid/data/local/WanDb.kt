package com.ryan.wanandroid.data.local

import androidx.room.Room
import com.ryan.wanandroid.common.utils.AppContextHolder
import com.ryan.wanandroid.common.utils.AppManager

object WanDb {
    private var database: WanRoom? = null
    fun db(): WanRoom {
        if (database?.isOpen == true) return database!!
        database = Room.databaseBuilder(
            AppManager.app, WanRoom::class.java, WanRoom.WAN_ROOM_NAME
        ).build()
        return database!!
    }
}