package com.ryan.wanandroid.http

import com.ryan.wanandroid.http.DeveloperHostInterceptor.Companion.DEVELOPER_HOST
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/**
 * 拦截指向虚拟 host [DEVELOPER_HOST] 的请求，依次尝试用备用镜像地址替换后重新发起请求。
 * 用于将网页中引用的、无法直接访问的资源地址（如自定义 CSS）重定向到可用的镜像服务器。
 */
class DeveloperHostInterceptor : Interceptor {
    companion object {
        private const val DEVELOPER_HOST = "goweii"
        
        // 按优先级排列，前面的失败（网络异常或非 2xx）会自动尝试下一个
        private val FALLBACK_BASE_URLS = listOf(
            "https://gitee.com/goweii/WanAndroidServer/raw/master",
            "https://goweii.gitee.io/wanandroidserver",
        )
    }
    
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.host != DEVELOPER_HOST) {
            return chain.proceed(request)
        }
        
        var lastError: IOException? = null
        for (rawBaseUrl in FALLBACK_BASE_URLS) {
            val baseUrl = rawBaseUrl.toHttpUrlOrNull() ?: continue
            val response = try {
                chain.proceed(request.withBaseUrl(baseUrl))
            } catch (e: IOException) {
                lastError = e
                continue
            }
            if (response.isSuccessful) {
                return response
            }
            response.close() // 非成功响应必须主动关闭，避免连接泄漏
        }
        
        throw lastError ?: IOException(
            "No reachable mirror for host \"$DEVELOPER_HOST\": ${request.url}"
        )
    }
    
    private fun Request.withBaseUrl(baseUrl: HttpUrl): Request {
        val newUrl = baseUrl.newBuilder()
            .apply { url.encodedPathSegments.forEach { addEncodedPathSegment(it) } }
            .encodedQuery(url.encodedQuery)
            .build()
        return newBuilder().url(newUrl).build()
    }
}