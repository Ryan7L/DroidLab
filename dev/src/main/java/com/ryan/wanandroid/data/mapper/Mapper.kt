package com.ryan.wanandroid.data.mapper

import com.ryan.wanandroid.data.local.entity.BookmarkEntity
import com.ryan.wanandroid.data.local.entity.ReadingRecordEntity
import com.ryan.wanandroid.data.remote.dto.AuthDto
import com.ryan.wanandroid.domain.model.AuthModel
import com.ryan.wanandroid.domain.model.BookmarkModel
import com.ryan.wanandroid.domain.model.ReadingRecordModel


fun BookmarkEntity.toModel() = BookmarkModel(
    url = url, title = title, time = time
)

fun ReadingRecordEntity.toModel() = ReadingRecordModel(
    url = url,
    title = title,
    time = time,
    lastTime = lastTime,
    percent = (percent.toFloat() / ReadingRecordEntity.PERCENT_SCALE).coerceIn(0f, 1f)
)

/** 供 Repository 把 0f~1f 的比例换算成落库用的整数刻度 */
internal fun Float.toStoredPercent(): Int =
    (coerceIn(0f, 1f) * ReadingRecordEntity.PERCENT_SCALE).toInt()

fun AuthDto.toModel() = AuthModel(
    email = email, username = username, password = password, avatar = icon, id = id
)
