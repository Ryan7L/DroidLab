package com.ryan.dev.data.mapper

import com.ryan.dev.data.remote.dto.TrendingDto
import com.ryan.dev.domain.model.TrendingModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

fun TrendingDto.toModel() = TrendingModel(
    title = title,
    url = url,
    source = source ?: "",
    content = content,
    publishTime = publishTime ?: dateFormat.format(Date()),
)