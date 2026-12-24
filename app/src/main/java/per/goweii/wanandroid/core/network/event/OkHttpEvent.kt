package per.goweii.wanandroid.core.network.event

import kotlinx.serialization.Serializable

/**
 * 单次 HTTP 请求的生命周期耗时与基础诊断数据。
 *
 * 所有时间戳均由 [OkHttpEventListener] 使用单调时钟 `SystemClock.elapsedRealtime()` 填充，
 * 避免系统时间/NTP 跳变引起的耗时失真，并保证异常中断场景下各阶段耗时不会出现负值。
 */
class OkHttpEvent {

    /** 仅供进程内监控回调使用，可能包含用户数据，不能写入日志。 */
    var url: String = ""

    internal var endpoint: String = "HTTP"

    /** HTTP 方法（GET / POST 等） */
    var method: String = ""

    /** HTTP 响应状态码，未收到响应头时为 0 */
    var httpCode: Int = 0

    /** 整个请求开始时间（elapsedRealtime ms） */
    var callStartTime: Long = 0L

    /** 整个请求结束时间（成功与失败均记录，elapsedRealtime ms） */
    var callEndTime: Long = 0L

    /** DNS 解析开始时间 */
    var dnsStartTime: Long = 0L

    /** DNS 解析结束时间 */
    var dnsEndTime: Long = 0L

    /** TCP 连接开始时间 */
    var connectStartTime: Long = 0L

    /** TCP 连接结束时间 */
    var connectEndTime: Long = 0L

    /** TLS 握手开始时间 */
    var secureConnectStart: Long = 0L

    /** TLS 握手结束时间 */
    var secureConnectEnd: Long = 0L

    /** 响应体大小（字节） */
    var responseBodySize: Long = 0L

    /** 请求是否成功完成 */
    var apiSuccess: Boolean = false

    /** 失败时的异常类型 */
    var errorReason: String? = null

    /**
     * 计算并生成结构化的 [NetData] 快照。
     */
    fun toNetData(): NetData = NetData(
        method = method,
        url = url,
        httpCode = httpCode,
        callTime = elapsedMillisOrZero(callStartTime, callEndTime),
        dnsParseTime = elapsedMillisOrZero(dnsStartTime, dnsEndTime),
        connectTime = elapsedMillisOrZero(connectStartTime, connectEndTime),
        secureConnectTime = elapsedMillisOrZero(secureConnectStart, secureConnectEnd),
        responseBodySize = responseBodySize,
        apiSuccess = apiSuccess,
        errorReason = errorReason,
    )

    // 只列举允许输出的字段，新增监控字段不会自动出现在控制台和文件日志中。
    override fun toString(): String = with(toNetData()) {
        "$method $endpoint code=$httpCode success=$apiSuccess total=${callTime}ms " +
            "dns=${dnsParseTime}ms tcp=${connectTime}ms tls=${secureConnectTime}ms bytes=$responseBodySize"
    }

    /** 未经历该阶段（start == 0）或中途异常终止（end < start）时归一为 0ms。 */
    private fun elapsedMillisOrZero(startMillis: Long, endMillis: Long): Long =
        if (startMillis > 0L && endMillis >= startMillis) endMillis - startMillis else 0L

    @Serializable
    data class NetData(
        val method: String,
        val url: String,
        val httpCode: Int,
        val callTime: Long,
        val dnsParseTime: Long,
        val connectTime: Long,
        val secureConnectTime: Long,
        val responseBodySize: Long,
        val apiSuccess: Boolean,
        val errorReason: String?,
    )
}
