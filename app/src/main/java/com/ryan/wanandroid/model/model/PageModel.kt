package com.ryan.wanandroid.model.model

data class PageModel<T>(
    val curPage: Int,
    val data: List<T>,
    val over: Boolean
)
