package com.crayon.droidlab.common.core.network.interceptor

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.crayon.droidlab.common.core.log.Log
import okhttp3.CacheControl
import okhttp3.Interceptor
import okhttp3.Response

/**
 * 网络状态感知拦截器
 *
 * 根据当前网络连接状态动态切换缓存策略：
 * - **有网络**：强制从网络获取最新数据（[CacheControl.FORCE_NETWORK]）
 * - **无网络**：强制使用本地缓存（[CacheControl.FORCE_CACHE]）
 *
 * 配合 [okhttp3.Cache] 使用，可实现离线模式下的数据展示。
 *
 * 注意：使用缓存需要在 OkHttpClient.Builder 中配置 [okhttp3.Cache]，
 * 且服务器响应头不能包含 `Cache-Control: no-store`。
 *
 * 兼容范围：API 23（Android 6.0）~ API 36
 */
class NoNetworkInterceptor(private val context: Context) : Interceptor {

    /**
     * 网络类型枚举
     */
    enum class NetworkType {
        /** WiFi 或有线网络 */
        WIFI,
        /** 移动网络（2G/3G/4G/5G） */
        CELLULAR,
        /** 无网络或获取失败 */
        NONE
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val cacheControl = if (isNetworkAvailable()) {
            CacheControl.FORCE_NETWORK  // 有网：强制走网络，保证数据新鲜
        } else {
            CacheControl.FORCE_CACHE    // 无网：降级使用本地缓存
        }

        val request = chain.request().newBuilder()
            .cacheControl(cacheControl)
            .build()

        return chain.proceed(request)
    }

    /**
     * 检查当前网络是否可用
     *
     * - API 23+：通过 [NetworkCapabilities] 精确判断，支持 VALIDATED 验证
     * - API 23 以下：通过已废弃的 [ConnectivityManager.getActiveNetworkInfo] 判断连接状态
     *
     * @return true 表示网络可用，false 表示无网络或获取状态失败
     */
    private fun isNetworkAvailable(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
                    as? ConnectivityManager ?: return false

            val capabilities = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
            // NET_CAPABILITY_INTERNET：声明具有网络访问能力
            // NET_CAPABILITY_VALIDATED：系统已实际验证可访问互联网
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (e: Exception) {
            Log.w("NoNetworkInterceptor", "Failed to check network availability", e)
            true // 异常时默认认为有网，优先保证正常请求流程
        }
    }

    companion object {

        /**
         * 获取当前网络类型
         *
         * @param context 上下文
         * @return 网络类型枚举 [NetworkType]
         */
        fun getNetworkType(context: Context): NetworkType {
            return try {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
                        as? ConnectivityManager ?: return NetworkType.NONE

                val capabilities = cm.getNetworkCapabilities(cm.activeNetwork) ?: return NetworkType.NONE
                when {
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkType.WIFI
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.CELLULAR
                    else -> NetworkType.NONE
                }
            } catch (e: Exception) {
                Log.w("NoNetworkInterceptor", "Failed to get network type", e)
                NetworkType.NONE
            }
        }
    }
}