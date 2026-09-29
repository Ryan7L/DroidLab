package com.ryan.dev.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GrayConfigDto(
    @SerialName("grayFilter")
    val enable: Boolean
)
