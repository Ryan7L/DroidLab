package com.ryan.wanandroid.model

data class BookChapterBean(
    val articleBean: ArticleBean,
    var time: Long = 0L,
    var percent: Float = 0F,
)