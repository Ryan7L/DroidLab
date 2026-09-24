package com.ryan.wanandroid.domain.model

data class AuthModel(
    val email: String,
    val password: String,
    val username: String,
    val avatar: String,
    val id: Int
) {
}