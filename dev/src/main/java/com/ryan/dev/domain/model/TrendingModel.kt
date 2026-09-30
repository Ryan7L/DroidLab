package com.ryan.dev.domain.model

data class TrendingModel(
    val title: String,
    val url: String,
    val source: String,
    val content: String?,
    val publishTime: String
)

