package per.goweii.wanandroid.core.util.coder

import java.security.MessageDigest

/**
 * MD5 摘要扩展（原 `MD5Coder.java` 的 Kotlin 扩展化，仅保留实际使用的字符串摘要能力）。
 * 空串返回空串；算法不可用时返回空串。
 */
fun String.md5(): String {
    if (isEmpty()) return ""
    return try {
        val digest = MessageDigest.getInstance("MD5").digest(toByteArray())
        digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    } catch (_: Exception) {
        ""
    }
}
