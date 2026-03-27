package com.ryan.droidlab.model.model

import kotlinx.serialization.Serializable

@Serializable
data class NaviModel(
    val articles: List<ArticleModel>,
    val cid: Int,
    val name: String
) {
}