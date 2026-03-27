package com.ryan.wanandroid.model.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Serializable
@Parcelize
data class ChapterModel(
    val id: Int,
    val name: String,
    val children: List<ChapterModel>
) : Parcelable{
}