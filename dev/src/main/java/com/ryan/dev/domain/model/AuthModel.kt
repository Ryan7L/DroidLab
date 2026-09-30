package com.ryan.dev.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class AuthModel(
    val email: String?,
    val username: String,
    val id: Int,
    val sex: Int,
    val signature: String?,
    val avatar: String?,
    val cover: String?
)
