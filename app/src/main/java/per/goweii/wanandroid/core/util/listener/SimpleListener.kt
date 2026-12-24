package per.goweii.wanandroid.core.util.listener

/**
 * 通用无参回调（原 `SimpleListener.java` 的 Kotlin 化）。
 * 声明为 fun interface 以保留 Kotlin SAM lambda 转换。
 */
fun interface SimpleListener {
    fun onResult()
}
