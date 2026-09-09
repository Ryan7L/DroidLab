package com.ryan.wanandroid.domain.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize


/**
 * 页面跳转所需的统一数据模型
 * 实现 Parcelable 方便直接放进 Intent
 */
@Parcelize
data class WebModel(
    val url: String = "",
    val title: String = "",
    val id: Int = 0,
    val authorName: String = "",
    val authorId: Int = 0,
    val forceWeb: Boolean = false,
    var favorite: Boolean = false,
    var favoriteId: Int = 0,
    var bookmark: Boolean = false
) : Parcelable
