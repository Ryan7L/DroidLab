package per.goweii.wanandroid.core.util

/**
 * 字符串空白整理扩展（原 `StringUtils.java` 的 Kotlin 扩展化）。
 * 均为 null 安全：接收者为 null 时返回空串。
 */

/** 移除全部空白字符。 */
fun String?.removeAllBank(): String =
    this?.replace(Regex("\\s*|\t|\r|\n"), "") ?: ""

/** 将连续 [count] 个及以上的空白折叠为单个空格，单独的制表/换行符也替换为单个空格。 */
fun String?.removeAllBank(count: Int): String =
    this?.replace(Regex("\\s{$count,}|\t|\r|\n"), " ") ?: ""
