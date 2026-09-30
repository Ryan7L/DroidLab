package com.ryan.dev.common.network.event

import com.ryan.dev.common.network.event.OkHttpEventListener.Companion.FACTORY
import com.ryan.dev.common.utils.log.Log
import okhttp3.Call
import okhttp3.Connection
import okhttp3.EventListener
import okhttp3.Handshake
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy

/**
 * OkHttp 请求生命周期事件监听器
 *
 * 通过实现 [EventListener] 在请求的各个阶段记录时间戳，最终汇总到 [OkHttpEvent] 并
 * 以 JSON 格式输出至日志，用于网络性能监控与问题排查。
 *
 * 监控指标包括：
 * - DNS 解析耗时
 * - TCP 建连耗时
 * - TLS 握手耗时
 * - 总请求耗时
 * - 响应体大小
 * - 请求成功/失败及原因
 *
 * 通过工厂模式（[FACTORY]）注入到 OkHttpClient，每个请求独立创建一个监听器实例，
 * 保证并发请求之间的数据隔离。
 *
 * 使用方式：
 * ```kotlin
 * OkHttpClient.Builder().eventListenerFactory(OkHttpEventListener.FACTORY)
 * ```
 */
class OkHttpEventListener(
    private val monitor: NetworkMonitor? = null
) : EventListener() {

    /** 当前请求的耗时事件数据容器，每个监听器实例对应一次请求 */
    private val okHttpEvent = OkHttpEvent()

    companion object {
        private const val TAG = "OkHttpEventListener"

        @Volatile
        private var globalMonitor: NetworkMonitor? = null

        /**
         * 设置全局网络监控回调
         *
         * @param monitor 监控回调实现，传 null 则清除
         */
        fun setMonitor(monitor: NetworkMonitor?) {
            globalMonitor = monitor
        }

        /**
         * EventListener 工厂，每次请求都会创建新的监听器实例，保证线程安全
         */
        val FACTORY = Factory { OkHttpEventListener(globalMonitor) }
    }

    // ----------------------------- 生命周期回调 -----------------------------

    /** 请求开始 */
    override fun callStart(call: Call) {
        super.callStart(call)
        okHttpEvent.callStartTime = System.currentTimeMillis()
    }

    /** DNS 解析开始 */
    override fun dnsStart(call: Call, domainName: String) {
        super.dnsStart(call, domainName)
        okHttpEvent.dnsStartTime = System.currentTimeMillis()
    }

    /** DNS 解析结束 */
    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
        super.dnsEnd(call, domainName, inetAddressList)
        okHttpEvent.dnsEndTime = System.currentTimeMillis()
    }

    /** TCP 连接开始 */
    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        super.connectStart(call, inetSocketAddress, proxy)
        okHttpEvent.connectStartTime = System.currentTimeMillis()
    }

    /** TCP 连接结束（含连接复用场景下的复用确认） */
    override fun connectEnd(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?
    ) {
        super.connectEnd(call, inetSocketAddress, proxy, protocol)
        okHttpEvent.connectEndTime = System.currentTimeMillis()
    }

    /** TLS 握手开始（HTTPS 请求才会触发） */
    override fun secureConnectStart(call: Call) {
        super.secureConnectStart(call)
        okHttpEvent.secureConnectStart = System.currentTimeMillis()
    }

    /** TLS 握手结束 */
    override fun secureConnectEnd(call: Call, handshake: Handshake?) {
        super.secureConnectEnd(call, handshake)
        okHttpEvent.secureConnectEnd = System.currentTimeMillis()
    }

    /** 连接失败（网络不可达、超时等）*/
    override fun connectFailed(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
        ioe: IOException
    ) {
        super.connectFailed(call, inetSocketAddress, proxy, protocol, ioe)
        Log.w(TAG, "connectFailed: ${ioe.message}")
    }

    // 连接获取/释放（连接池管理，通常无需特殊处理）
    override fun connectionAcquired(call: Call, connection: Connection) =
        super.connectionAcquired(call, connection)

    override fun connectionReleased(call: Call, connection: Connection) =
        super.connectionReleased(call, connection)

    // 请求头/请求体发送（如需统计上行耗时可在此记录时间戳）
    override fun requestHeadersStart(call: Call) = super.requestHeadersStart(call)
    override fun requestHeadersEnd(call: Call, request: Request) =
        super.requestHeadersEnd(call, request)

    override fun requestBodyStart(call: Call) = super.requestBodyStart(call)
    override fun requestBodyEnd(call: Call, byteCount: Long) = super.requestBodyEnd(call, byteCount)

    // 响应头接收（如需统计 TTFB 可在此记录时间戳）
    override fun responseHeadersStart(call: Call) = super.responseHeadersStart(call)
    override fun responseHeadersEnd(call: Call, response: Response) =
        super.responseHeadersEnd(call, response)

    override fun responseBodyStart(call: Call) = super.responseBodyStart(call)

    /** 响应体接收完毕，记录响应体大小 */
    override fun responseBodyEnd(call: Call, byteCount: Long) {
        super.responseBodyEnd(call, byteCount)
        okHttpEvent.responseBodySize = byteCount
    }

    /** 请求成功完成，记录结束时间并输出耗时日志 */
    override fun callEnd(call: Call) {
        super.callEnd(call)
        okHttpEvent.callEndTime = System.currentTimeMillis()
        okHttpEvent.apiSuccess = true
        Log.i(TAG, okHttpEvent.toString())
        monitor?.onEvent(okHttpEvent)
    }

    /** 请求失败，记录错误原因并输出日志 */
    override fun callFailed(call: Call, ioe: IOException) {
        super.callFailed(call, ioe)
        okHttpEvent.apiSuccess = false
        okHttpEvent.errorReason = Log.getStackTraceString(ioe)
        Log.e(TAG, "callFailed: ${okHttpEvent.errorReason}")
        Log.i(TAG, okHttpEvent.toString())
        monitor?.onEvent(okHttpEvent)
    }
}