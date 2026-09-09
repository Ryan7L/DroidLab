package com.ryan.wanandroid.common.utils

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 表示一个闭区间时间范围 [start, end]。
 *
 * 设计要点：
 * 1. 不可变（Immutable）：start/end 一旦构造完成不可再变，避免外部拿到实例后
 *    意外修改导致区间语义被破坏（比如线程间共享时的可见性问题）。
 * 2. 自动纠正顺序：调用方传入的两个 Date 不要求自己保证先后顺序，
 *    构造时内部自动比较并纠正，谁小谁是 start，避免调用方每次都要自己判断。
 * 3. 命名沿用 start/end 而非原 Java 版本的 from/to：
 *    from/to 更像"数据搬运"场景的介词（from A to B），
 *    start/end 更贴近"这是一个区间"的语义，含义更直接。
 */
class DateRangeEntity(start: Date, end: Date)  {

    /**
     * 区间起点（较早的时间）。
     * 声明为顶层 val 但不在声明处赋值，实际赋值放在 init 块里——
     * Kotlin 允许这种"延迟赋值"，只要保证每条执行路径都恰好赋值一次即可，
     * 编译器会做"明确赋值"检查，不会出现使用了未初始化属性的情况。
     */
    val start: Date

    /**
     * 区间终点（较晚的时间）。
     */
    val end: Date

    init {
        // 用构造函数传入的两个参数名 start/end（区别于外部真正的 this.start/this.end），
        // 比较大小后决定谁赋给区间起点、谁赋给区间终点。
        // 这里对应原 Java 版本构造函数里的 if (from.before(to)) 逻辑，行为完全一致。
        if (start.before(end)) {
            // 传入的 start 本来就更早，顺序符合预期，直接对应赋值
            this.start = start
            this.end = end
        } else {
            // 传入的 start 反而更晚（或相等），说明调用方传反了，交换赋值来纠正
            this.start = end
            this.end = start
        }
    }

    /**
     * 判断"此刻"是否落在该区间内。
     * 相当于 contains(Date()) 的语法糖，方便"是否在活动期内""是否在生效期内"这类高频调用场景。
     */
    fun containsNow(): Boolean = contains(Date())

    /**
     * 判断给定时间是否落在 [start, end] 闭区间内（包含边界）。
     *
     * 用 !before(start) && !after(end) 而不是 date >= start && date <= end，
     * 是因为 Date 本身没有重载比较运算符，只有 before/after/equals 这几个方法，
     * "不早于 start 且不晚于 end" 在语义上等价于闭区间包含判断，
     * 同时也隐含处理了 date 恰好等于 start 或 end 的情况（都算包含）。
     */
    fun contains(date: Date): Boolean = !date.before(start) && !date.after(end)

    companion object {

        /**
         * 后端约定的时间字符串格式：年月日时分，不含秒，例如 202001010000 表示 2020-01-01 00:00。
         */
        private const val DATE_PATTERN = "yyyyMMddHHmm"

        /**
         * 解析单个时间区间字符串，支持两种格式：
         * - 单点时间："202001010000"，表示 start 和 end 是同一个时刻（区间退化为一个点）
         * - 区间时间："202001010000-202001020000"，用 "-" 分隔起止时间
         *
         * @param dateRange 待解析的原始字符串
         * @return 解析成功返回 DateRangeEntity；格式不合法（抛 ParseException）
         *         或分段解析结果为 null 时，统一返回 null，交由调用方决定如何处理
         *         （比如批量解析时直接跳过这一条，见下面的 parse(List) 重载）
         */
        fun parse(dateRange: String): DateRangeEntity? {
            // SimpleDateFormat 本身不是线程安全的，容易在多线程下解析出错乱的结果。
            // 这里选择"每次调用新建一个局部实例"而不是做成静态共享变量，
            // 用空间换安全，避免引入额外的同步开销或 ThreadLocal 包装。
            val sdf = SimpleDateFormat(DATE_PATTERN, Locale.getDefault())

            return try {
                // 通过是否包含 "-" 来判断是单点时间还是区间时间
                val separatorIndex = dateRange.indexOf("-")

                if (separatorIndex == -1) {
                    // 没有分隔符：整串就是同一个时间点，构造一个"起止相同"的区间
                    // sdf.parse 在解析失败时按 Java 契约通常会抛 ParseException，
                    // 但某些边界输入也可能返回 null，这里用 ?: return null 做兜底，
                    // 避免后面把 null Date 传进构造函数导致 NPE
                    val date = sdf.parse(dateRange) ?: return null
                    DateRangeEntity(date, date)
                } else {
                    // 有分隔符：按下标切成两段分别解析
                    // substring(0, separatorIndex) 取 "-" 之前的部分作为起点
                    val from = sdf.parse(dateRange.substring(0, separatorIndex)) ?: return null
                    // substring(separatorIndex + 1) 取 "-" 之后的部分作为终点
                    val to = sdf.parse(dateRange.substring(separatorIndex + 1)) ?: return null
                    // 两段谁先谁后不需要在这里判断，交给构造函数里的 init 块自动纠正
                    DateRangeEntity(from, to)
                }
            } catch (e: ParseException) {
                // 格式不合法（比如位数不对、包含非数字字符等），按约定返回 null 而不是抛出异常，
                // 让调用方（尤其是下面的批量解析）可以用"跳过它"的方式优雅处理脏数据
                null
            }
        }

        /**
         * 批量解析时间区间字符串列表，自动跳过其中解析失败的项。
         *
         * @param dateRanges 待解析的字符串列表；传 null 时直接返回 null，
         *                    语义上保持"没有输入就没有输出"，与原 Java 版本行为一致
         * @return 解析结果列表（可能比输入短，因为跳过了非法项）；
         *         输入为 null 时返回 null
         */
        fun parse(dateRanges: List<String>?): List<DateRangeEntity>? {
            // 提前处理 null 输入，避免进入下面的集合操作
            dateRanges ?: return null

            // mapNotNull：对每个元素调用 parse(it)，同时自动丢弃返回值为 null 的项，
            // 等价于原 Java 版本里"手动 new ArrayList + for 循环 + if (entity != null) add"的组合，
            // 但用一行标准库调用表达了同样的"解析 + 过滤失败项"的意图
            return dateRanges.mapNotNull { parse(it) }
        }
    }
}