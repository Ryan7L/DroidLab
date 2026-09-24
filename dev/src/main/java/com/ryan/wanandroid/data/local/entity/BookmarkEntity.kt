package com.ryan.wanandroid.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class BookmarkEntity(
    @PrimaryKey
    val url: String,
    val title: String,
    val time: Long
)
