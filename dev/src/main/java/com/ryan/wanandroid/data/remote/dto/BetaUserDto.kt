package com.ryan.wanandroid.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 *    {"userId": 20382,"userName": "goweii"},
 *
 */
@Serializable
data class BetaUserDto(
    @SerialName("userId")
    val id: Int,
    @SerialName("userName")
    val name: String
)
