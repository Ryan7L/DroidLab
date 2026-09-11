package com.crayon.droidlab.common.core.network.event

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json


/**
 * HTTP 请求生命周期耗时数据模型
 *
 * 由 [OkHttpEventListener] 在各生命周期回调中填充时间戳，
 * 最终在请求结束时（[OkHttpEventListener.callEnd] / [OkHttpEventListener.callFailed]）
 * 计算各阶段耗时并序列化为 JSON 日志输出。
 *
 * 各时间节点示意（单位：毫秒）：
 * ```
 * callStart → dnsStart → dnsEnd → connectStart → [secureStart → secureEnd] → connectEnd
 *           → requestHeadersStart → requestBodyStart → responseHeadersStart
 *           → responseBodyStart → responseBodyEnd → callEnd
 * ```
 */
class OkHttpEvent {

    // ---- 原始时间戳（由 OkHttpEventListener 填充）----

    /** 整个请求开始的时间戳 */
    var callStartTime: Long = 0

    /** 整个请求结束的时间戳（仅成功时有值） */
    var callEndTime: Long = 0

    /** DNS 解析开始时间戳 */
    var dnsStartTime: Long = 0

    /** DNS 解析结束时间戳 */
    var dnsEndTime: Long = 0

    /** TCP 连接开始时间戳 */
    var connectStartTime: Long = 0

    /** TCP 连接结束时间戳 */
    var connectEndTime: Long = 0

    /** TLS 握手开始时间戳 */
    var secureConnectStart: Long = 0

    /** TLS 握手结束时间戳 */
    var secureConnectEnd: Long = 0

    /** 响应体大小（字节） */
    var responseBodySize: Long = 0

    /** 请求是否成功 */
    var apiSuccess: Boolean = false

    /** 失败时的错误原因（堆栈字符串） */
    var errorReason: String? = null

    /** 缓存的 NetData 实例，避免重复计算 */
    private var cachedNetData: NetData? = null

    /**
     * 将耗时数据转换为 [NetData] 结构体
     *
     * 结果会被缓存，多次调用不会重复计算。
     */
    fun toNetData(): NetData {
        return cachedNetData ?: NetData(
            callTime = callEndTime - callStartTime,
            dnsParseTime = dnsEndTime - dnsStartTime,
            connectTime = connectEndTime - connectStartTime,
            secureConnectTime = secureConnectEnd - secureConnectStart,
            responseBodySize = responseBodySize,
            apiSuccess = apiSuccess,
            errorReason = errorReason
        ).also { cachedNetData = it }
    }

    /**
     * 将耗时数据序列化为 JSON 字符串用于日志输出
     *
     * 各字段说明：
     * - `callTime`：总耗时（callEnd - callStart）
     * - `dnsParseTime`：DNS 解析耗时（dnsEnd - dnsStart）
     * - `connectTime`：TCP 建连耗时（connectEnd - connectStart，不含 DNS）
     * - `secureConnectTime`：TLS 握手耗时（secureEnd - secureStart）
     * - `responseBodySize`：响应体大小（字节）
     */
    override fun toString(): String {
        return "NetData: ${Json.encodeToString(toNetData())}"
    }

    /**
     * 各阶段耗时的结构化数据，用于 JSON 序列化后的日志分析
     *
     * @param callTime           总请求耗时（ms）
     * @param dnsParseTime       DNS 解析耗时（ms）
     * @param connectTime        TCP 建连耗时（ms，不含 DNS）
     * @param secureConnectTime  TLS 握手耗时（ms）
     * @param responseBodySize   响应体大小（bytes）
     * @param apiSuccess         请求是否成功
     * @param errorReason        失败原因，成功时为 null
     */
    @Serializable
    data class NetData(
        val callTime: Long,
        val dnsParseTime: Long,
        val connectTime: Long,
        val secureConnectTime: Long,
        val responseBodySize: Long,
        val apiSuccess: Boolean,
        val errorReason: String?
    )
}