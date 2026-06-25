package com.ryan.devdroid.model.model

data class BookChapterModel(
    val articleModel: ArticleModel,
    var time: Long = 0L,
    var percent: Float = 0F,
)