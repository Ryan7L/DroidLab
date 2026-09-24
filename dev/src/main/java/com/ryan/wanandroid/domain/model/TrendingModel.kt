package com.ryan.wanandroid.domain.model

data class TrendingModel(
    val title: String,
    val url: String,
    val source: String,
    val content: String?,
    val publishTime: String
)
