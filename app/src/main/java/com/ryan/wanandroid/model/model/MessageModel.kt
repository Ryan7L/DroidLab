package com.ryan.wanandroid.model.model

data class MessageModel(
    val date: Long,
    val fromUser: String,
    val id: Int,
    val message: String,
    val niceDate: String,
    val tag: String,
    val title: String,
    val realLink: String,
)