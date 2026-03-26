package com.ryan.wanandroid.model.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Serializable
@Parcelize
data class BookModel(
    val id: Int,
    val cover: String,
    val author: String,
    val name: String,
    val desc: String,
    val license: String,
    val licenseLink: String,
) : Parcelable {
}