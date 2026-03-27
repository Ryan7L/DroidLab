package com.ryan.wanandroid.model.model

import com.ryan.wanandroid.model.model.ArticleModel
import kotlinx.serialization.Serializable

@Serializable
data class NaviModel(
    val articles: List<ArticleModel>,
    val cid: Int,
    val name: String
) {
}