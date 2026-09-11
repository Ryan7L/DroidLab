package com.crayon.droidlab.common.core.network.event

/**
 * 网络性能监控回调接口
 *
 * 用于解耦 [OkHttpEventListener] 与日志系统的直接依赖。
 * 调用方可实现此接口，自定义监控数据的处理方式（如上报到 APM 系统、写入本地文件等）。
 *
 * 使用示例：
 * ```kotlin
 * RetrofitClient.setMonitor { event ->
 *     if (event.apiSuccess) {
 *         Analytics.trackNetworkEvent(event.toNetData())
 *     }
 * }
 * ```
 */
fun interface NetworkMonitor {
    /**
     * 请求完成时的回调
     *
     * @param event 包含本次请求的完整耗时数据
     */
    fun onEvent(event: OkHttpEvent)
}
