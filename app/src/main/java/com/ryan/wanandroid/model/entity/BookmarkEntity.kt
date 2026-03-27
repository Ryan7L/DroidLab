package com.ryan.wanandroid.model.entity

import androidx.room.Entity

/**
 * 书签数据库实体
 *
 * 对应数据库表 BookmarkEntity，以 [link] 作为主键，确保同一链接不会重复收藏。
 *
 * @param link  文章链接，作为唯一主键
 * @param title 文章标题
 * @param time  收藏时间戳（毫秒），用于按时间倒序排列
 */
@Entity(primaryKeys = ["link"])
data class BookmarkEntity(
    val link: String,
    val title: String,
    val time: Long
)