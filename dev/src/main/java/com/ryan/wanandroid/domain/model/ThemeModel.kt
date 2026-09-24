package com.ryan.wanandroid.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class ThemeModel(
    val grayEnable: Boolean,
    val theme: String,
    val homePageTitle: String,
    val actionBarBgColor: String,
    val actionBarBgImageUrl: String,
    val secondFloorBgImageUrl: String,
    val secondFloorBgImageBlurPercent: Float,
    val enableAtNow: Boolean
) {
    companion object {
        @JvmField
        val DEFAULT = ThemeModel(
            grayEnable = false,
            homePageTitle = "首页",
            actionBarBgColor = "#f5f5f5",
            actionBarBgImageUrl = "",
            secondFloorBgImageUrl ="",
            secondFloorBgImageBlurPercent = 0.0f,
            enableAtNow = false,
            theme = "default"
        )
    }
    
}
