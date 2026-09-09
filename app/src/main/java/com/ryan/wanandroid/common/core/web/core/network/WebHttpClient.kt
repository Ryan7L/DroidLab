package com.ryan.wanandroid.common.core.web.core.network

import com.ryan.wanandroid.http.DeveloperHostInterceptor
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 专用于抓取网页内资源（HTML/CSS/图片等）的 HTTP 客户端。
 *
 * 与业务 API 网络层（Retrofit/RxHttp）完全独立，原因：
 * 1. 这里请求的是页面引用的任意第三方资源，不需要走业务鉴权/登录态相关拦截器；
 * 2. 调用方是 [android.webkit.WebViewClient.shouldInterceptRequest]，该回调要求同步返回
 *    [android.webkit.WebResourceResponse]，因此这里必须用 [Call.execute] 阻塞式调用，
 *    无法也不应该套协程异步 API；
 * 3. 需要比业务接口更激进的超时策略——页面资源加载慢，应当快速失败、交还给 WebView
 *    自己处理，而不是长时间占住 shouldInterceptRequest 所在的线程。
 */
object WebHttpClient {
    
    /**
     * 模拟浏览器的默认 UA，部分网站会拒绝非浏览器 UA 的请求。
     * 需要自定义 UA 的调用方（如 [com.ryan.wanandroid.common.core.web.cache.HtmlCacheManager]）
     * 应直接引用这个常量，而不是各自再硬编码一份。
     */
    const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 6.0; Nexus 5 Build/MRA58N) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/87.0.4280.88 Mobile Safari/537.36"
    
    // 页面内资源请求要"快速失败"，超时都设得比默认值（10s）更短
    private const val CONNECT_TIMEOUT_SECONDS = 5L
    private const val READ_TIMEOUT_SECONDS = 8L
    private const val WRITE_TIMEOUT_SECONDS = 5L
    
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .addInterceptor(DeveloperHostInterceptor())
        .build()
    
    /**
     * 构建一次资源请求（不执行）。
     *
     * @param method 显式指定 HTTP 方法，目前仅支持 GET/HEAD 等无请求体的方法。
     *   若传入 POST/PUT/PATCH，[Request.Builder.method] 会因为 body 为 null 而抛出
     *   [IllegalArgumentException]——本模块目前所有调用方都只传 "GET"，如需支持带请求体的
     *   方法，需要扩展该函数签名以接收 body。
     */
    fun request(
        url: String,
        userAgent: String? = null,
        headers: Map<String, String>? = null,
        method: String? = null
    ): Call {
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("USER-AGENT", userAgent ?: DEFAULT_USER_AGENT)
        
        method?.let { requestBuilder.method(it, null) }
        headers?.forEach { (key, value) -> requestBuilder.addHeader(key, value) }
        
        return okHttpClient.newCall(requestBuilder.build())
    }
    
    /**
     * 同步执行请求并返回响应体字符串；失败（非 2xx 或网络异常）统一返回 null。
     *
     * 用 [Response.use] 包裹，保证无论成功、非 2xx 还是抛异常，底层连接都会被正确释放——
     * 旧实现只在 `isSuccessful` 分支里读取并关闭了 body，非成功响应的连接会一直不被释放，
     * 相当于隐性的连接池泄漏。
     */
    fun Call.stringRespBody(): String? {
        return try {
            execute().use { response ->
                if (response.isSuccessful) response.body.string() else null
            }
        } catch (e: IOException) {
            null
        }
    }
}
