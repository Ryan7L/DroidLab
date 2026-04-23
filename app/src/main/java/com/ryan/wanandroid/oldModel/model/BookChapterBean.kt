package com.ryan.wanandroid.oldModel.model

data class BookChapterBean(
    val articleModel: ArticleModel,
    var time: Long = 0L,
    var percent: Float = 0F,
)