package com.ryan.devdroid.model.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class BookModel(
    val author: String,
    val cover: String,
    val desc: String,
    val id: Int,
    val license: String,
    val licenseLink: String,
    val name: String,
): Parcelable {
}