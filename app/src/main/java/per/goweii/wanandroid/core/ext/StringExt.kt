package per.goweii.wanandroid.core.ext

import java.security.MessageDigest
import kotlin.random.Random

/** 移除字符串中的全部空白字符。 */
fun String?.removeAllBlank(): String =
    this?.replace(Regex("\\s+"), "") ?: ""

/** 将连续 [count] 个及以上空白字符或制表/换行符折叠为单个空格。 */
fun String?.removeAllBlank(count: Int): String =
    this?.replace(Regex("\\s{$count,}|[\\t\\r\\n]"), " ") ?: ""

/** 生成指定长度的随机英文字母串。 */
fun Int.randomLetter(): String {
    if (this <= 0) return ""
    return buildString(this) {
        repeat(this@randomLetter) {
            val base = if (Random.nextBoolean()) 'a' else 'A'
            append(base + Random.nextInt(26))
        }
    }
}

/** 计算字符串小写十六进制 MD5 摘要；空串或算法不可用时返回空串。 */
fun String.md5(): String {
    if (isEmpty()) return ""
    return try {
        val digest = MessageDigest.getInstance("MD5").digest(toByteArray())
        digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    } catch (_: Exception) {
        ""
    }
}
