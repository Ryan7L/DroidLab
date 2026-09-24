package com.crayon.droidlab.data.mapper

import com.crayon.droidlab.data.remote.dto.TrendingDto
import com.crayon.droidlab.domain.model.TrendingModel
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