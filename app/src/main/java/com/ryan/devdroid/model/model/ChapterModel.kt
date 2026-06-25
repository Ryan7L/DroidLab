package com.ryan.devdroid.model.model


data class ChapterModel(
    val id: Int,
    val name: String,
    val children: List<ChapterModel>,
): java.io.Serializable
