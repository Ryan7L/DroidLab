package com.ryan.wanandroid.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class ThemeConfigModel(
    val grayEnable: Boolean,
    /** 对应 [com.ryan.dev.utils.ThemeSkin] 的 code，0=默认, 1=RED, 2=GREEN, 3=GOLD, 4=PINK */
    val theme: Int,
    val homePageTitle: String,
    val actionBarBgColor: String,
    val actionBarBgImageUrl: String,
    val secondFloorBgImageUrl: String,
    val secondFloorBgImageBlurPercent: Float,
    val enableAtNow: Boolean
) {
    companion object {
        @JvmField
        val DEFAULT = ThemeConfigModel(
            grayEnable = false,
            homePageTitle = "首页",
            actionBarBgColor = "#f5f5f5",
            actionBarBgImageUrl = "",
            secondFloorBgImageUrl = "",
            secondFloorBgImageBlurPercent = 0.0f,
            enableAtNow = false,
            theme = 0
        )
    }
}
