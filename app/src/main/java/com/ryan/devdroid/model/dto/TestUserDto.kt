package com.ryan.devdroid.model.dto

import kotlinx.serialization.Serializable

/**
 *       {"userId": 20382,"userName": "goweii"},
 *
 */
@Serializable
data class TestUserDto(
    val userId: Int,
    val userName: String
)