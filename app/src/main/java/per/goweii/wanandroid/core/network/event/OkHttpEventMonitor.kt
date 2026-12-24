package per.goweii.wanandroid.core.network.event

/**
 * OkHttp 请求耗时与指标回调接口。
 *
 * 用于解耦 [OkHttpEventListener] 与具体的日志/APM 上报实现。
 *
 * 示例：
 * ```kotlin
 * OkHttpEventListener.setMonitor { event ->
 *     val metrics = event.toNetData()
 *     // 上报 APM 或记录慢请求
 * }
 * ```
 */
fun interface OkHttpEventMonitor {
    /**
     * 单次 HTTP 请求结束（成功或失败）时的回调。
     */
    fun onEvent(event: OkHttpEvent)
}
