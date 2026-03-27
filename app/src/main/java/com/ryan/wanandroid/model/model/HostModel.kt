package com.ryan.wanandroid.model.model

import kotlinx.serialization.Serializable

@Serializable
data class HostModel(
    val host: String,
    val custom: Boolean,

    ) {
    var enable: Boolean = false
}



