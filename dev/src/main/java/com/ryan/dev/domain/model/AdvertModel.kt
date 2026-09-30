package com.ryan.dev.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AdvertModel(
    val displayMode: Int,
    @SerialName("durationMs") val duration: Long,
    val route: String,
    val imageUrl: String,
    val enable: Boolean
)
