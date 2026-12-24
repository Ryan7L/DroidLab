package per.goweii.wanandroid.core.util.listener

/**
 * 通用结果回调（原 `SimpleCallback.java` 的 Kotlin 化）。
 * 声明为 fun interface 以保留 Kotlin SAM  lambda 转换；无参回调场景可用 `SimpleCallback<Void?>`。
 */
fun interface SimpleCallback<E> {
    fun onResult(data: E)
}
