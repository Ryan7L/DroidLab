package com.ryan.wanandroid.model.model

import kotlinx.serialization.Serializable

@Serializable
data class PageModel<T>(
    val currPage: Int,
    val data: List<T>,
    val over: Boolean,
) {
}