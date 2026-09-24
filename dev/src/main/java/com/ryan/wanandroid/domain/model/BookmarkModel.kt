package com.ryan.wanandroid.domain.model

data class BookmarkModel(
    override val url: String,
    override val title: String,
    override val time: Long
): RecordModel(url, title, time) {
}