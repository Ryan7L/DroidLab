package com.ryan.devdroid.common.core.web.dispatch

import java.util.concurrent.CopyOnWriteArrayList

/**
 * 表示一个可取消的任务。
 * 统一 OkHttp Call、协程 Job、Future 等的 cancel 形态。
 */
fun interface Cancelable {
    fun cancel()
}

/**
 * 单次页面生命周期的"拦截请求作用域"。
 *
 * 页面离开时调用 [cancelAll]，即可尽量阻止剩余网络/IO 继续占用资源。
 * 线程安全：shouldInterceptRequest 可能并发触发。
 */
class RequestScope {
    private val cancelables = CopyOnWriteArrayList<Cancelable>()

    fun register(cancelable: Cancelable) {
        cancelables.add(cancelable)
    }

    fun cancelAll() {
        cancelables.forEach { runCatching { it.cancel() } }
        cancelables.clear()
    }
}
