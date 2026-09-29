package com.ryan.dev.data.remote.dto.poetrydto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SentenceDataDto(
    @SerialName("id") val id: String? = null,
    @SerialName("content") val content: String? = null,
    @SerialName("popularity") val popularity: Int? = null,
    @SerialName("origin") val origin: OriginDto? = null,
    @SerialName("recommendReasons") val recommendReasons: List<String>? = null,
    @SerialName("cacheAt") val cacheAt: String? = null
)

@Serializable
data class OriginDto(
    @SerialName("title") val title: String? = null,
    @SerialName("dynasty") val dynasty: String? = null,
    @SerialName("author") val author: String? = null,
    @SerialName("content") val content: List<String>? = null,
    @SerialName("translate") val translate: List<String>? = null
)
