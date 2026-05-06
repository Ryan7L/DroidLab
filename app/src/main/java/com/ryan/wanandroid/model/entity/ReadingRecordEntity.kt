package com.ryan.wanandroid.model.entity

import androidx.annotation.FloatRange
import androidx.annotation.IntRange
import androidx.room.Entity
import androidx.room.Index
import com.ryan.wanandroid.model.entity.ReadingRecordEntity.Companion.MAX_PERCENT
import com.ryan.wanandroid.model.entity.ReadingRecordEntity.Companion.MIN_PERCENT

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
 * @param lastReadTime 最近阅读时间戳（毫秒），用于按最近阅读时间排序
 * @param percent  阅读进度，范围 [MIN_PERCENT] ~ [MAX_PERCENT]
 */
@Entity(
    tableName = "reading_record",
    primaryKeys = ["link"],
    indices = [Index("lastReadTime"), Index("type")]
)
data class ReadingRecordEntity(
    
    /** 唯一标识（文章 / 章节链接） */
    val link: String,
    
    /** 标题（冗余字段，避免 join，提高列表性能） */
    val title: String,
    
    /** 首次阅读时间 */
    val createdTime: Long,
    
    /** 最近阅读时间（用于排序） */
    val lastReadTime: Long,
    
    /**
     * 阅读进度（0 ~ 10000）
     * 使用 Int 避免浮点精度问题
     */
    @param:IntRange(from = MIN_PERCENT.toLong(), to = MAX_PERCENT.toLong()) val percent: Int,
    
    /**
     * 内容类型（书籍章节 / 文章）
     */
    val type: ReadingType
) {
    
    companion object {
        const val MIN_PERCENT = 0
        
        /** 100% = 10000（保留两位小数精度） */
        const val MAX_PERCENT = 10000
    }
    
    /**
     * 转换为 0f ~ 1f，供 UI 使用
     */
    val progress: Float
        @FloatRange(from = 0.0, to = 1.0) get() = (percent.toFloat() / MAX_PERCENT).coerceIn(0f, 1f)
    
    /**
     * 是否已读完成
     */
    val isFinished: Boolean
        get() = percent >= MAX_PERCENT
}

