package com.ryan.wanandroid.utils

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 日期范围数据类
 *
 * 内部以时间戳（Long）存储起止时间，避免 [Date] 序列化兼容问题。
 * 推荐通过 [DateRangeUtils.parse] 工厂方法创建实例。
 *
 * @param startMs 起始时间戳（毫秒），始终 ≤ [endMs]
 * @param endMs   结束时间戳（毫秒），始终 ≥ [startMs]
 */
@Serializable
@Parcelize
data class DateRange(
    val startMs: Long,
    val endMs: Long
) : Parcelable {

    /** 起始时间（每次访问新建对象，避免外部篡改） */
    val startDate: Date get() = Date(startMs)

    /** 结束时间（每次访问新建对象，避免外部篡改） */
    val endDate: Date get() = Date(endMs)
}

/**
 * 日期范围工具类
 *
 * 提供 [DateRange] 的解析、创建及判断功能，所有方法均为静态（通过伴生对象暴露），
 * 无需实例化即可使用：
 *
 * ```kotlin
 * val range = DateRangeUtils.parse("202001010000-202001020000")
 * val inRange = DateRangeUtils.contains(range, Date())
 * ```
 *
 * 支持的字符串格式：
 * - 单点时刻：`"202001010000"`              → startMs == endMs
 * - 时间区间：`"202001010000-202001020000"` → startMs < endMs（自动排序）
 */
object DateRangeUtils {

    /**
     * [SimpleDateFormat] 非线程安全，每次调用均新建实例。
     */
    private val formatter: SimpleDateFormat
        get() = SimpleDateFormat("yyyyMMddHHmm", Locale.getDefault())

    // -------------------------------------------------------------------------
    // 创建 / 解析
    // -------------------------------------------------------------------------

    /**
     * 解析日期范围字符串，返回 [DateRange]。
     *
     * @param dateRange 格式为 `"yyyyMMddHHmm"` 或 `"yyyyMMddHHmm-yyyyMMddHHmm"`
     * @return 解析成功返回 [DateRange]，格式非法返回 `null`
     */
    fun parse(dateRange: String): DateRange? = runCatching {
        val sdf = formatter
        val separatorIndex = dateRange.indexOf("-")

        if (separatorIndex == -1) {
            val ms = sdf.parse(dateRange)?.time ?: return null
            create(startMs = ms, endMs = ms)
        } else {
            val startMs = sdf.parse(dateRange.take(separatorIndex))?.time ?: return null
            val endMs = sdf.parse(dateRange.substring(separatorIndex + 1))?.time ?: return null
            create(startMs = startMs, endMs = endMs)
        }
    }.getOrNull()

    /**
     * 批量解析日期字符串列表，非法项自动过滤。
     *
     * @param dateRanges 原始字符串列表，允许为 `null`
     * @return 解析成功的实体列表；输入为 `null` 时返回 `null`
     */
    fun parse(dateRanges: List<String>?): List<DateRange>? =
        dateRanges?.mapNotNull { parse(it) }

    /**
     * 直接以时间戳创建 [DateRange]，自动修正 startMs > endMs 的顺序。
     *
     * @param startMs 起始时间戳（毫秒）
     * @param endMs   结束时间戳（毫秒）
     */
    fun create(startMs: Long, endMs: Long): DateRange =
        if (startMs <= endMs) DateRange(startMs, endMs)
        else DateRange(startMs = endMs, endMs = startMs)

    /**
     * 以 [Date] 对象创建 [DateRange]，自动修正顺序。
     *
     * @param start 起始日期
     * @param end   结束日期
     */
    fun create(start: Date, end: Date): DateRange =
        create(startMs = start.time, endMs = end.time)

    // -------------------------------------------------------------------------
    // 判断
    // -------------------------------------------------------------------------

    /**
     * 判断指定日期是否在范围内（含边界）。
     *
     * @param range 目标范围
     * @param date  待判断日期
     */
    fun contains(range: DateRange, date: Date): Boolean =
        date.time in range.startMs..range.endMs

    /**
     * 判断当前时刻是否在范围内（含边界）。
     *
     * @param range 目标范围
     */
    fun containsNow(range: DateRange): Boolean =
        System.currentTimeMillis() in range.startMs..range.endMs

    /**
     * 判断两个 [DateRange] 是否存在重叠。
     *
     * @param a 范围 A
     * @param b 范围 B
     */
    fun overlaps(a: DateRange, b: DateRange): Boolean =
        a.startMs <= b.endMs && b.startMs <= a.endMs
}