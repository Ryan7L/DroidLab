package com.ryan.devdroid.domain.model

data class ThemeMode(
    val grayEnable: Boolean,
    val theme: String?,
    val homePageTitle: String?,
    val actionBarBgColor: String?,
    val actionBarBgImageUrl: String?,
    val secondFloorBgImageUrl: String?,
    val secondFloorBgImageBlurPercent: Float,
    val enableAtNow: Boolean
) {
    companion object {
        @JvmField
        val DEFAULT = ThemeMode(
            grayEnable = false,
            homePageTitle = null,
            actionBarBgColor = null,
            actionBarBgImageUrl = null,
            secondFloorBgImageUrl = null,
            secondFloorBgImageBlurPercent = 0.0f,
            enableAtNow = false,
            theme = null
        )
    }
    
}
