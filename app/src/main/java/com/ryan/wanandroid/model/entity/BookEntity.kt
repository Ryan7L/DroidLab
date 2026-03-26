package com.ryan.wanandroid.model.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "Book")
data class BookEntity(
    @PrimaryKey
    val id: Int,
    val cover: String,
    val author: String,
    val name: String,
    val desc: String,
    val license: String,
    val licenseLink: String,
)