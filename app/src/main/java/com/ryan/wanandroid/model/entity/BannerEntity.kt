package com.ryan.wanandroid.model.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "Banner")
@Serializable
data class BannerEntity(
    val source: Int,//1 代表官方 2 代表开发者
    val title: String,
    val desc: String?,
    val id: Int?,
    @PrimaryKey
    val imgUrl: String,
    val isVisible: Int?,
    val order: Int?,
    val route: String?,
    val url: String?,
    val footer: Boolean
) {}