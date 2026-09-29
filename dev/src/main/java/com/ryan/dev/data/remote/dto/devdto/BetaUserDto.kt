package com.ryan.dev.data.remote.dto

import kotlinx.serialization.Serializable
@Serializable
data class BetaUserDto(
    val userId: Long,
    val username: String
)