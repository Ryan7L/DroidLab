package com.ryan.dev.data.remote.dto.devdto

import kotlinx.serialization.Serializable
@Serializable
data class BetaUserDto(
    val userId: Long,
    val username: String
)