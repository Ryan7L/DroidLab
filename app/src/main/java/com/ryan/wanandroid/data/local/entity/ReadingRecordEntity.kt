package com.ryan.wanandroid.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ReadingRecordEntity",
    indices = [Index(value = ["lastTime"])] // 分页/裁剪查询都按 lastTime DESC 排序，加索引避免全表扫描
)
data class ReadingRecordEntity(
    @PrimaryKey
    val url: String,
    val title: String,
    val time: Long,
    val lastTime: Long,
    val percent: Int
) {
    companion object {
        /** percent 在数据库里按 [0, PERCENT_SCALE] 的整数存储，避免 Float 精度问题 */
        const val PERCENT_SCALE = 10000
    }
}