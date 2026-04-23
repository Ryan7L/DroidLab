package com.ryan.wanandroid.model.model

data class BookChapterModel(
    val articleModel: ArticleModel,
    var time: Long = 0L,
    var percent: Float = 0F,
)