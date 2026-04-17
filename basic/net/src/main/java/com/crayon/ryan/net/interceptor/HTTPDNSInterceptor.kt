//package com.crayon.ryan.net.interceptor
//
//import android.content.Context
//import com.alibaba.sdk.android.httpdns.HttpDns
//import okhttp3.Interceptor
//import okhttp3.Response
//
///**
// * HTTP DNS 拦截器
// *
// * 在请求发出前，将 URL 中的域名替换为阿里云 HttpDns 解析到的 IP 地址，
// * 同时通过 `Host` 请求头保留原始域名，确保服务端 SNI（Server Name Indication）
// * 以及虚拟主机路由正常工作。
// *
// * 适用场景：
// * - 防止运营商 DNS 劫持
// * - 绕过本地 DNS 缓存，加速首次连接
// *
// * ⚠️ 注意：
// * - 此拦截器与 [com.crayon.ryan.net.OkHttpDNS] 的功能有重叠，
// *   两者同时启用时，[OkHttpDNS] 已在 OkHttp 内部处理 DNS 解析，
// *   此拦截器会在此之前再做一次 URL 替换，可能导致 Host 头与实际 IP 不一致。
// *   建议二选一使用，推荐优先使用 [OkHttpDNS]（更贴近 OkHttp 的设计）。
// * - HTTPS 场景下直接替换 URL 中的 Host 为 IP，可能造成 SSL 证书校验失败，
// *   需配合 [com.crayon.ryan.net.TrustAllCerts] 或自定义 HostnameVerifier 使用。
// *
// * @param context 用于初始化 HttpDns SDK，建议传入 Application Context
// */
//class HTTPDNSInterceptor(private val context: Context?) : Interceptor {
//
//    override fun intercept(chain: Interceptor.Chain): Response {
//        val originalRequest = chain.request()
//        val originalUrl = originalRequest.url
//
//        // 尝试通过 HttpDns 异步接口获取缓存 IP（非阻塞，无缓存时返回 null）
//        val resolvedIp = HttpDns.getService(context)?.getIpByHostAsync(originalUrl.host)
//
//        // 未解析到 IP 则直接使用原始请求，避免修改 URL 引入错误
//        if (resolvedIp.isNullOrEmpty()) {
//            return chain.proceed(originalRequest)
//        }
//
//        // 将 URL 中的 hostname 替换为 IP，保留其他部分（path、query、port 等）
//        val newUrl = originalUrl.newBuilder()
//            .host(resolvedIp)
//            .build()
//
//        val newRequest = originalRequest.newBuilder()
//            .url(newUrl)
//            // 保留原始 Host 头，以支持虚拟主机和 SNI
//            .header("Host", originalUrl.host)
//            .build()
//
//        return chain.proceed(newRequest)
//    }
//}