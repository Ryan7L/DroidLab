package com.ryan.devdroid.domain.model

import androidx.annotation.FloatRange

data class ReadingRecordModel(
    val url: String,
    val title: String,
    val time: Long,
    val lastTime: Long,
    @field:FloatRange(0.0, 1.0)
    val percent: Float
)
