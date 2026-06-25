package com.ryan.devdroid.model.dto

import kotlinx.serialization.Serializable

@Serializable
data class ArticleTagDto(val name: String, val url: String) {
}