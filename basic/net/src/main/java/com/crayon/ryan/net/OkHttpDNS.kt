//package com.crayon.ryan.net
//
//import android.content.Context
//import com.alibaba.sdk.android.httpdns.HttpDns
//import com.alibaba.sdk.android.httpdns.HttpDnsService
//import okhttp3.Dns
//import java.net.InetAddress
//import java.net.UnknownHostException
//
///**
// * 基于阿里云 HttpDns 的自定义 DNS 解析器
// *
// * 通过将域名解析托管给阿里云 HttpDns 服务，可以：
// * - 防止 DNS 劫持（运营商 LocalDNS 污染）
// * - 降低 DNS 解析延迟（就近接入）
// * - 提升海外或弱网环境下的解析成功率
// *
// * 使用方式：
// * ```kotlin
// * OkHttpClient.Builder().dns(OkHttpDNS.get(context))
// * ```
// *
// * 注意：需要在 HttpDns 控制台完成账号配置后方可生效。
// */
//class OkHttpDNS private constructor(context: Context) : Dns {
//
//    /** 阿里云 HttpDns 服务实例 */
//    private val httpDnsService: HttpDnsService? = HttpDns.getService(context)
//
//    companion object {
//        @Volatile
//        private var instance: OkHttpDNS? = null
//
//        /**
//         * 获取 [OkHttpDNS] 单例
//         *
//         * @param context 建议传入 Application Context，避免内存泄漏
//         */
//        fun get(context: Context): OkHttpDNS {
//            return instance ?: synchronized(this) {
//                instance ?: OkHttpDNS(context.applicationContext).also { instance = it }
//            }
//        }
//    }
//
//    /**
//     * 执行 DNS 解析
//     *
//     * 优先使用阿里云 HttpDns 异步接口获取 IP，若获取失败则回退到系统默认 DNS。
//     *
//     * @param hostname 待解析的域名
//     * @return 解析得到的 [InetAddress] 列表
//     * @throws UnknownHostException 系统 DNS 也解析失败时抛出
//     */
//    override fun lookup(hostname: String): List<InetAddress> {
//        // getIpByHostAsync：非阻塞异步接口，立即返回缓存 IP 或 null
//        val resolvedIp = httpDnsService?.getIpByHostAsync(hostname)
//
//        return if (!resolvedIp.isNullOrEmpty()) {
//            // 使用 HttpDns 解析结果，InetAddress.getAllByName 支持同时返回多个地址
//            InetAddress.getAllByName(resolvedIp).toList()
//        } else {
//            // 回退到系统 DNS（LocalDNS）
//            Dns.SYSTEM.lookup(hostname)
//        }
//    }
//}