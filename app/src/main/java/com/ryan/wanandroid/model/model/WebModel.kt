package com.ryan.wanandroid.model.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class WebModel(
    var url: String = "",
    val title: String = "",
    val articleId: Int = -1,
    val collectId: Int = -1,
    var collected: Boolean = false,
    val author: String = ""
): Parcelable {
}