package per.goweii.wanandroid.domain.model.common

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 远程配置生效时间区间（格式 `yyyyMMddHHmm` 或 `yyyyMMddHHmm-yyyyMMddHHmm`）。
 */
data class DateRange(
    val from: Date,
    val to: Date,
) {
    fun containsNow(): Boolean = contains(Date(System.currentTimeMillis()))

    fun contains(date: Date): Boolean = !date.before(from) && !date.after(to)

    companion object {
        private const val PATTERN = "yyyyMMddHHmm"

        fun of(start: Date, end: Date): DateRange =
            if (start.before(end)) DateRange(start, end) else DateRange(end, start)

        fun parse(dateRange: String?): DateRange? {
            val raw = dateRange?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return try {
                val sdf = SimpleDateFormat(PATTERN, Locale.US)
                val index = raw.indexOf('-')
                if (index == -1) {
                    val d = sdf.parse(raw) ?: return null
                    DateRange(d, d)
                } else {
                    val from = sdf.parse(raw.substring(0, index)) ?: return null
                    val to = sdf.parse(raw.substring(index + 1)) ?: return null
                    of(from, to)
                }
            } catch (_: ParseException) {
                null
            }
        }

        fun parse(dateRanges: List<String>?): List<DateRange>? {
            if (dateRanges == null) return null
            return dateRanges.mapNotNull(::parse)
        }
    }
}
