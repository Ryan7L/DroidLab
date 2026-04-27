package com.ryan.wanandroid.model.model

data class DynamicThemeConfigModel(
    val gray: Boolean,
    val theme: String,
    val homeTitle: String?,
    val actionBarBgColor: String,
    val actionBarBgImageUrl: String,
    val secondFloorBgImageUrl: String,
    val secondFloorBgImageBlurPercent: Float,
    val enableNow: Boolean
) {
}