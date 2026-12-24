package per.goweii.wanandroid.core.util

import kotlin.random.Random

/**
 * 随机字母串扩展（原 `RandomUtils.java` 的 Kotlin 扩展化）。
 * 接收者为生成长度；长度 <= 0 时返回空串。
 */
fun Int.randomLetter(): String {
    if (this <= 0) return ""
    return buildString(this) {
        repeat(this@randomLetter) {
            val base = if (Random.nextBoolean()) 'a' else 'A'
            append(base + Random.nextInt(26))
        }
    }
}
