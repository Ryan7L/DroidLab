package com.ryan.wanandroid.model.model

import com.ryan.wanandroid.model.dto.ShowMode

data class SplashAdModel(
    val showMode: ShowMode,
    val shouldShowNow: Boolean,
    val duration: Long,
    val route: String,
    val img: String
)
