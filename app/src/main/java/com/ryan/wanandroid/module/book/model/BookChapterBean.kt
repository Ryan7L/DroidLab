package com.ryan.wanandroid.module.book.model

import com.ryan.wanandroid.module.main.model.ArticleBean

data class BookChapterBean(
    val articleBean: ArticleBean,
    var time: Long = 0L,
    var percent: Float = 0F,
)