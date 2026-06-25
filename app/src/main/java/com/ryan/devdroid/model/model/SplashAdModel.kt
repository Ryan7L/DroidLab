package com.ryan.devdroid.model.model

import com.ryan.devdroid.model.dto.ShowMode

data class SplashAdModel(
    val showMode: ShowMode,
    val shouldShowNow: Boolean,
    val duration: Long,
    val route: String,
    val img: String
)
