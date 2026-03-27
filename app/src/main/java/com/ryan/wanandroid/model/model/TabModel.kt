package com.ryan.wanandroid.model.model

import androidx.annotation.DrawableRes

data class TabModel(
    val name: String,
    @param:DrawableRes
    val iconRes: Int,
    var msgCount: Int
)