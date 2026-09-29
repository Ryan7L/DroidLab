package com.ryan.dev.data.remote.response

import kotlinx.serialization.Serializable

@Serializable
data class DevResponse<T>(
    val code: Int,
    val data:T,
    val msg: String
)
