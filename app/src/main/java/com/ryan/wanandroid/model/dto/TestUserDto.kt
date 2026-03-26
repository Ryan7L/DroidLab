package com.ryan.wanandroid.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 *           {
 *              "userId": 20382,
 *              "userName": "goweii"
 *          }
 *
 * @property id
 * @property name
 */
@Serializable
data class TestUserDto(
    @SerialName("userId") val id: Int,
    @SerialName("userName") val name: String,
) {
}