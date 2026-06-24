package com.ryan.wanandroid.http

import com.ryan.wanandroid.http.DomainReplaceInterceptor.Companion.GOWEII_HOST
import com.ryan.wanandroid.http.DomainReplaceInterceptor.Companion.HOST_REPLACEMENTS
import com.ryan.wanandroid.utils.utils.LogUtils
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/**
 * OkHttp 拦截器：处理特殊 host 的请求
 *
 * 职责：
 * 1. 统一规范化 host（如去除 www. 前缀）
 * 2. 将 [GOWEII_HOST] 域名的请求依次尝试备用地址，实现自动降级
 */
class DomainReplaceInterceptor : Interceptor {
    
    override fun intercept(chain: Interceptor.Chain): Response {
        // 规范化 host，如 www.wanandroid.com → wanandroid.com
        val request = chain.request().withNormalizedHost()
        
        // 非 goweii 虚拟域名，直接放行
        if (request.url.host != GOWEII_HOST) {
            return chain.proceed(request)
        }
        
        // 依次尝试备用地址，返回第一个成功的响应
        return FALLBACK_BASE_URLS
            .firstNotNullOfOrNull { fallbackBaseUrl ->
                runCatching { chain.tryProceedWithBaseUrl(fallbackBaseUrl, request) }
                    .getOrNull()
                    ?.takeIf { it.isSuccessful }
            }
            ?: throw IOException("All goweii host fallback URLs failed.")
    }
    
    /**
     * 根据 [HOST_REPLACEMENTS] 替换 request 中的 host
     * 若当前 host 不在替换表中，则直接返回原 request
     */
    private fun Request.withNormalizedHost(): Request {
        val replacedHost = HOST_REPLACEMENTS[url.host] ?: return this
        val replacedUrl = url.newBuilder().host(replacedHost).build()
        return newBuilder().url(replacedUrl).build()
    }
    
    /**
     * 用 [fallbackBaseUrl] 替换 [request] 中的 baseUrl 后发起请求
     *
     * 例：goweii://some/path?q=1 + https://example.com → https://example.com/some/path?q=1
     */
    private fun Interceptor.Chain.tryProceedWithBaseUrl(
        fallbackBaseUrl: HttpUrl,
        request: Request
    ): Response {
        val redirectedUrl = request.url.redirectTo(fallbackBaseUrl)
        LogUtils.d(TAG, "tryProceedWithBaseUrl: $redirectedUrl")
        return proceed(request.newBuilder().url(redirectedUrl).build())
    }
    
    /**
     * 保留当前 url 的 path 和 query，将 baseUrl 部分替换为 [targetBaseUrl]
     *
     * 例：https://goweii/foo/bar?q=1 → https://target.com/foo/bar?q=1
     */
    private fun HttpUrl.redirectTo(targetBaseUrl: HttpUrl): HttpUrl {
        return targetBaseUrl.newBuilder().apply {
            encodedPathSegments.forEach { pathSegment -> addEncodedPathSegment(pathSegment) }
            encodedQuery(this@redirectTo.encodedQuery)
        }.build()
    }
    
    companion object {
        private const val TAG = "DomainReplaceInterceptor"
        
        /** goweii 自定义虚拟域名，用于标识需要降级处理的请求 */
        private const val GOWEII_HOST = "goweii"
        
        /**
         * host 规范化替换表
         * key: 原始 host，value: 目标 host
         */
        private val HOST_REPLACEMENTS = mapOf(
            "www.wanandroid.com" to "wanandroid.com",
        )
        
        /**
         * goweii 虚拟域名的备用地址列表，按优先级从高到低排列
         * - Raw 地址优先：响应更快，直接返回文件内容
         * - Page 地址兜底：Raw 不可用时的最终降级
         */
        private val FALLBACK_BASE_URLS = listOf(
            "https://gitee.com/goweii/WanAndroidServer/raw/master",
            "https://goweii.gitee.io/wanandroidserver",
        ).mapNotNull { it.toHttpUrlOrNull() }
    }
}