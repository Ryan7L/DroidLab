package com.ryan.wanandroid.model.entity

import androidx.annotation.FloatRange
import androidx.annotation.IntRange
import androidx.room.Entity
import com.ryan.wanandroid.model.entity.ReadHistoryEntity.Companion.MAX_PERCENT
import com.ryan.wanandroid.model.entity.ReadHistoryEntity.Companion.MIN_PERCENT

/**
 * 阅读历史数据库实体
 *
 * 对应数据库表 ReadHistoryEntity，以 [link] 作为主键。
 * 阅读进度使用整型 [percent] 存储（0 ~ [MAX_PERCENT]），避免浮点精度问题，
 * 可通过 [percentFloat] 转换为 0.0 ~ 1.0 的浮点进度供 UI 使用。
 *
 * @param link     文章链接，作为唯一主键
 * @param title    文章标题
 * @param time     首次阅读时间戳（毫秒）
 * @param lastTime 最近阅读时间戳（毫秒），用于按最近阅读时间排序
 * @param percent  阅读进度，范围 [MIN_PERCENT] ~ [MAX_PERCENT]
 */
@Entity(primaryKeys = ["link"])
data class ReadHistoryEntity(
    val link: String,
    val title: String,
    val time: Long,
    val lastTime: Long,
    @param:IntRange(from = 0, to = 10000) val percent: Int,
) {
    companion object {
        /** 进度最小值，对应 0% */
        const val MIN_PERCENT = 0

        /**
         * 进度最大值，对应 100%。
         * 使用 10000 而非 100，保留两位小数精度（如 3.45% → 345）
         */
        const val MAX_PERCENT = 10000
    }

    /**
     * 将整型进度转换为 0.0 ~ 1.0 的浮点进度，供 UI 层（如 ProgressBar）直接使用。
     * 使用 [coerceIn] 确保数值始终在合法范围内。
     */
    val percentFloat: Float
        @FloatRange(from = 0.0, to = 1.0)
        get() = (percent.toFloat() / MAX_PERCENT.toFloat()).coerceIn(0f, 1f)
}