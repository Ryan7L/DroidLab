package com.ryan.wanandroid.model.model

import kotlinx.serialization.Serializable

@Serializable
data class BannerModel(
    val title: String,
    val desc: String?,
    val id: Int?,
    val imgUrl: String,
    val visible: Int?,
    val order: Int?,
    val route: String?,
    val url: String?,
    val footer: Boolean
)