package per.goweii.wanandroid.core.network.interceptor

import android.content.Context
import per.goweii.wanandroid.core.network.NetworkMonitor
import okhttp3.CacheControl
import okhttp3.Interceptor
import okhttp3.Response
import java.util.concurrent.TimeUnit

/**
 * 离线缓存降级拦截器（复用全局 [NetworkMonitor]）。
 *
 * 策略：
 * - **有网络**：保持原始请求的 [CacheControl]，不破坏正常的 `ETag` / `304` 协商缓存机制。
 * - **无网络 + GET 请求**：降级为仅读本地缓存（`onlyIfCached` + 最大过期宽限 [maxStaleSeconds]），
 *   配合 `OkHttpClient.cache(...)` 实现离线内容展示；缓存未命中时 OkHttp 返回 504。
 * - **无网络 + 非 GET 请求**（如 POST 登录/收藏）：不强行读缓存，交由 OkHttp 正常失败并由上层映射为网络错误。
 */
class NoNetworkInterceptor(
    private val networkMonitor: NetworkMonitor,
    private val maxStaleSeconds: Int = DEFAULT_MAX_STALE_SECONDS,
) : Interceptor {

    constructor(
        context: Context,
        maxStaleSeconds: Int = DEFAULT_MAX_STALE_SECONDS,
    ) : this(NetworkMonitor(context.applicationContext), maxStaleSeconds)

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val isGetRequest = originalRequest.method.equals("GET", ignoreCase = true)

        if (!isGetRequest || networkMonitor.isConnected()) {
            return chain.proceed(originalRequest)
        }

        val offlineCacheControl = CacheControl.Builder()
            .onlyIfCached()
            .maxStale(maxStaleSeconds, TimeUnit.SECONDS)
            .build()

        val offlineRequest = originalRequest.newBuilder()
            .cacheControl(offlineCacheControl)
            .build()

        return chain.proceed(offlineRequest)
    }

    companion object {
        private const val DEFAULT_MAX_STALE_SECONDS = 7 * 24 * 60 * 60 // 7 天
    }
}
