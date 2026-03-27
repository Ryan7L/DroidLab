package com.ryan.droidlab.model.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Serializable
data class ArticleModel(
    var top: Boolean,
    val author: String,
    val chapterId: Int,
    val chapterName: String,
    var collect: Boolean,
    val desc: String,
    val envelopePic: String,
    val fresh: Boolean,
    val id: Int,
    val link: String,
    val niceDate: String,
    val superChapterId: Int,
    val superChapterName: String,
    val title: String,
    val userId: Int,
    val tag: List<ArticleTagModel>

) {
}

