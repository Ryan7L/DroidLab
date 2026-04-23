package com.ryan.wanandroid.model.model

data class BannerModel(
    val imgUrl: String, val title: String, val route: String, val isOfficial: Boolean = false, val isFooter: Boolean = false
)
