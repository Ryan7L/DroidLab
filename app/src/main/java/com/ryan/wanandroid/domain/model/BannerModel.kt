package com.ryan.wanandroid.domain.model

data class BannerModel(
    val imgUrl: String, val title: String, val route: String, val isDeveloperBanner: Boolean = false, val isFooter: Boolean = false
)
