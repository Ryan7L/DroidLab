package com.ryan.dev.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class HomeConfigModel(
    val homeTitle: String?,
    val toolbarBgColor: String,
    val toolbarBgUrl: String,
    val secondFloorBgUrl: String,
    val secondFloorBgBlur: Double,
    val enableAtNow: Boolean
)
