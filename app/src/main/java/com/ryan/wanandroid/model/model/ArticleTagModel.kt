package com.ryan.droidlab.model.model

import kotlinx.serialization.Serializable

@Serializable
data class ArticleTagModel(  val name: String, val url: String) {
}