package com.ryan.wanandroid.utils

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * 日期范围的字符串格式：yyyyMMddHHmm
 *
 * 示例：
 * - 单个时间点：  "202001010000"          → 2020-01-01 00:00
 * - 时间范围：    "202001010000-202001020000" → 2020-01-01 00:00 ~ 2020-01-02 00:00
 *
 * [DateTimeFormatter] 是不可变对象，线程安全，声明为顶层常量复用同一实例。
 * 对比旧版 [java.text.SimpleDateFormat]：后者有状态且非线程安全，在并发场景下必须每次新建实例。
 */
private val FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmm")

/**
 * 表示一个闭区间的日期范围 **[start, endInclusive]**。
 *
 * ### 实现 [ClosedRange] 的好处
 * Kotlin 标准库的 [ClosedRange] 提供了默认的 [contains] 实现，
 * 同时使 `dateTime in dateRange` 这样的操作符语法自然可用：
 * ```kotlin
 * val range = DateRange(from, to)
 * if (LocalDateTime.now() in range) { ... }
 * ```
 *
 * ### 为什么使用 [LocalDateTime] 而非 [java.util.Date]
 * - [LocalDateTime] 是不可变对象，无线程安全问题
 * - API 语义清晰（`isBefore` / `isAfter` 等），不易误用
 * - 配合 [DateTimeFormatter] 可彻底告别 [java.text.SimpleDateFormat]
 *
 * > **注意**：[LocalDateTime] 不携带时区信息。
 * > 若业务需要处理跨时区场景，请改用 [java.time.ZonedDateTime]。
 *
 * @property start        范围起点（闭区间，包含该时刻）
 * @property endInclusive 范围终点（闭区间，包含该时刻）
 */
data class DateRange(
    override val start: LocalDateTime,
    override val endInclusive: LocalDateTime
) : ClosedRange<LocalDateTime> {

    /**
     * 构造时校验 [start] 不晚于 [endInclusive]。
     *
     * 若顺序可能颠倒，请使用 [DateRange.of] 工厂方法，它会自动归一化顺序。
     * 直接使用构造函数传入顺序错误的参数将抛出 [IllegalArgumentException]。
     */
    init {
        require(start <= endInclusive) {
            "start($start) must not be after endInclusive($endInclusive)"
        }
    }

    /**
     * 判断**当前时刻**是否在本范围内。
     *
     * 等价于 `LocalDateTime.now() in this`，封装为具名方法以提升可读性。
     *
     * @return `true` 表示当前时刻处于 [start, endInclusive] 区间内
     */
    fun containsNow(): Boolean = LocalDateTime.now() in this

    companion object {

        /**
         * 工厂方法：创建 [DateRange] 并**自动归一化**参数顺序。
         *
         * 当 [a] 与 [b] 的先后顺序不确定时（例如直接来自用户输入或网络数据），
         * 优先使用此方法而非直接调用构造函数，以避免 [IllegalArgumentException]。
         *
         * ```kotlin
         * // 无论顺序如何，均可安全调用
         * val range = DateRange.of(laterTime, earlierTime)
         * ```
         *
         * @param a 时间点 A（顺序任意）
         * @param b 时间点 B（顺序任意）
         * @return 以较早时刻为 [start]、较晚时刻为 [endInclusive] 的 [DateRange]
         */
        fun of(a: LocalDateTime, b: LocalDateTime): DateRange =
            if (a <= b) DateRange(a, b) else DateRange(b, a)
    }
}

/**
 * [DateRange] 的解析工具类。
 *
 * 所有解析方法均**不抛出异常**：输入不合法时静默返回 `null` 或跳过该条目，
 * 由调用方决定如何处理缺失值，符合 Kotlin 的空安全惯例。
 *
 * ### 支持的字符串格式
 * | 格式 | 示例 | 含义 |
 * |------|------|------|
 * | `yyyyMMddHHmm` | `"202001010000"` | 时间点（from = to） |
 * | `yyyyMMddHHmm-yyyyMMddHHmm` | `"202001010000-202001020000"` | 时间范围 |
 */
object DateRangeParser {

    /**
     * 解析单条日期范围字符串。
     *
     * 解析流程：
     * 1. 输入为 `null` → 直接返回 `null`
     * 2. 不含 `-`     → 解析为单个时间点，from 与 to 相同
     * 3. 含 `-`       → 以第一个 `-` 为分隔符，分别解析 from 和 to，
     *                   并通过 [DateRange.of] 自动归一化顺序
     * 4. 格式非法     → 捕获 [DateTimeParseException]，返回 `null`
     *
     * @param raw 待解析的字符串，允许为 `null`
     * @return 解析成功返回 [DateRange]，失败返回 `null`
     */
    fun parse(raw: String?): DateRange? {
        raw ?: return null
        return try {
            val index = raw.indexOf('-')
            if (index == -1) {
                // 无连字符：整段字符串视为单一时间点，构造长度为零的退化区间
                val d = LocalDateTime.parse(raw, FORMATTER)
                DateRange(d, d)
            } else {
                // 有连字符：以第一个 '-' 切分，分别解析两端时间
                DateRange.of(
                    LocalDateTime.parse(raw.substring(0, index), FORMATTER),
                    LocalDateTime.parse(raw.substring(index + 1), FORMATTER)
                )
            }
        } catch (_: DateTimeParseException) {
            // 格式不匹配时静默返回 null，由调用方处理
            null
        }
    }

    /**
     * 批量解析日期范围字符串列表。
     *
     * - 输入为 `null` → 返回 `null`（区别于空列表，保留语义差异）
     * - 列表中格式非法的条目会被**静默跳过**，不影响其他条目的解析
     *
     * ```kotlin
     * val ranges = DateRangeParser.parse(
     *     listOf("202001010000", "INVALID", "202006010000-202012312359")
     * )
     * // 结果：包含 2 个有效 DateRange，"INVALID" 已被丢弃
     * ```
     *
     * @param raws 待解析的字符串列表，允许为 `null`
     * @return 解析成功的 [DateRange] 列表；输入为 `null` 时返回 `null`
     */
    fun parse(raws: List<String>?): List<DateRange>? = raws?.mapNotNull(::parse)
}

// ==================== 扩展函数 ====================
// 以下扩展函数让调用侧代码更加流式、符合 Kotlin 惯用风格。
// 它们是对 DateRangeParser / DateRange 能力的"语法糖"封装，不含额外业务逻辑。

/**
 * 将字符串解析为 [DateRange]。
 *
 * 是 [DateRangeParser.parse] 的扩展函数形式，支持链式调用：
 * ```kotlin
 * val isActive = "202001010000-202512312359".toDateRange()?.containsNow() ?: false
 * ```
 *
 * @return 解析成功返回 [DateRange]，格式非法返回 `null`
 */
fun String.toDateRange(): DateRange? = DateRangeParser.parse(this)

/**
 * 将字符串列表批量解析为 [DateRange] 列表，非法条目会被静默过滤。
 *
 * ```kotlin
 * val ranges = listOf("202001010000", "202006010000-202012312359").toDateRanges()
 * ```
 *
 * @return 所有成功解析的 [DateRange] 组成的列表（可能为空列表，但不为 `null`）
 */
fun List<String>.toDateRanges(): List<DateRange> = mapNotNull { it.toDateRange() }

/**
 * 判断列表中**是否存在**至少一个范围包含当前时刻。
 *
 * ```kotlin
 * if (ranges.containsNow()) showBanner()
 * ```
 *
 * @return 若有任意 [DateRange] 包含当前时刻则返回 `true`，列表为空时返回 `false`
 */
fun List<DateRange>.containsNow(): Boolean = any { it.containsNow() }

/**
 * 判断列表中**是否存在**至少一个范围包含指定时刻 [dt]。
 *
 * ```kotlin
 * val target = LocalDateTime.of(2023, 6, 1, 12, 0)
 * if (ranges.contains(target)) handleEvent()
 * ```
 *
 * @param dt 待判断的时刻
 * @return 若有任意 [DateRange] 包含 [dt] 则返回 `true`，列表为空时返回 `false`
 */
fun List<DateRange>.contains(dt: LocalDateTime): Boolean = any { dt in it }