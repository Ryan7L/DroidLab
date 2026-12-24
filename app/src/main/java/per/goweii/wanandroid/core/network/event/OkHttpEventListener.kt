package per.goweii.wanandroid.core.network.event

import android.os.SystemClock
import per.goweii.wanandroid.core.log.AppLogger
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.Handshake
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Invocation
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy

/**
 * OkHttp 请求生命周期耗时监听器。
 *
 * 使用 [SystemClock.elapsedRealtime] 单调时钟记录 DNS / TCP / TLS / 总耗时、URL、HTTP 状态码与响应大小，
 * 通过 [FACTORY] 为每次请求创建独立实例以保证并发隔离。
 *
 * 日志输出使用 [AppLogger] 惰性重载，Release 模式下自动跳过 JSON 序列化开销。
 */
class OkHttpEventListener(
    private val monitor: OkHttpEventMonitor? = null,
    private val logEnabled: Boolean = false,
) : EventListener() {

    private val okHttpEvent = OkHttpEvent()

    companion object {
        private const val TAG = "OkHttpEventListener"

        @Volatile
        private var globalMonitor: OkHttpEventMonitor? = null

        /**
         * 设置全局请求耗时监控回调（传 null 清除）。
         */
        fun setMonitor(monitor: OkHttpEventMonitor?) {
            globalMonitor = monitor
        }

        /**
         * EventListener 工厂，每次请求独立创建实例。
         */
        fun factory(level: HttpLoggingInterceptor.Level) = Factory {
            OkHttpEventListener(globalMonitor, level != HttpLoggingInterceptor.Level.NONE)
        }
    }

    override fun callStart(call: Call) {
        super.callStart(call)
        val request = call.request()
        okHttpEvent.method = request.method
        okHttpEvent.url = request.url.toString()
        okHttpEvent.endpoint = request.tag(Invocation::class.java)?.method()?.name ?: "HTTP"
        okHttpEvent.callStartTime = currentElapsedMillis()
    }

    override fun dnsStart(call: Call, domainName: String) {
        super.dnsStart(call, domainName)
        okHttpEvent.dnsStartTime = currentElapsedMillis()
    }

    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
        super.dnsEnd(call, domainName, inetAddressList)
        okHttpEvent.dnsEndTime = currentElapsedMillis()
    }

    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        super.connectStart(call, inetSocketAddress, proxy)
        okHttpEvent.connectStartTime = currentElapsedMillis()
    }

    override fun connectEnd(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
    ) {
        super.connectEnd(call, inetSocketAddress, proxy, protocol)
        okHttpEvent.connectEndTime = currentElapsedMillis()
    }

    override fun secureConnectStart(call: Call) {
        super.secureConnectStart(call)
        okHttpEvent.secureConnectStart = currentElapsedMillis()
    }

    override fun secureConnectEnd(call: Call, handshake: Handshake?) {
        super.secureConnectEnd(call, handshake)
        okHttpEvent.secureConnectEnd = currentElapsedMillis()
    }

    override fun connectFailed(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
        ioe: IOException,
    ) {
        super.connectFailed(call, inetSocketAddress, proxy, protocol, ioe)
        // 连接失败时补记结束时间，保留失败阶段的真实耗时
        okHttpEvent.connectEndTime = currentElapsedMillis()
    }

    override fun responseHeadersEnd(call: Call, response: Response) {
        super.responseHeadersEnd(call, response)
        okHttpEvent.httpCode = response.code
    }

    override fun responseBodyEnd(call: Call, byteCount: Long) {
        super.responseBodyEnd(call, byteCount)
        okHttpEvent.responseBodySize = byteCount
    }

    override fun callEnd(call: Call) {
        super.callEnd(call)
        okHttpEvent.callEndTime = currentElapsedMillis()
        okHttpEvent.apiSuccess = true
        if (logEnabled) AppLogger.d(TAG) { okHttpEvent.toString() }
        monitor?.onEvent(okHttpEvent)
    }

    override fun callFailed(call: Call, ioe: IOException) {
        super.callFailed(call, ioe)
        okHttpEvent.callEndTime = currentElapsedMillis()
        okHttpEvent.apiSuccess = false
        okHttpEvent.errorReason = ioe.javaClass.simpleName
        if (logEnabled) AppLogger.d(TAG) { okHttpEvent.toString() }
        monitor?.onEvent(okHttpEvent)
    }

    private fun currentElapsedMillis(): Long = SystemClock.elapsedRealtime()
}
