package com.ryan.wanandroid.domain.model

data class UserProfileModel(
    var email: String,
    var username: String,
    var id: Int,
    var gender: Int,
    val signature: String?,
    val avatar: String?,
    val cover: String?
)