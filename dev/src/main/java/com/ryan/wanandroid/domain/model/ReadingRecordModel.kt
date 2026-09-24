package com.ryan.wanandroid.domain.model

import androidx.annotation.FloatRange

data class ReadingRecordModel(
    override val url: String,
    override val title: String,
    override val time: Long,
    val lastTime: Long,
    @field:FloatRange(0.0, 1.0)
    val percent: Float
): RecordModel(url, title, time)
