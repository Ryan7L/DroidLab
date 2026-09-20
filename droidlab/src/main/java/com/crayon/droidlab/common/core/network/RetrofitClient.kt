package com.crayon.droidlab.common.core.network

import android.content.Context
import com.crayon.droidlab.common.core.network.event.OkHttpEventListener
import com.crayon.droidlab.common.core.network.interceptor.NoNetworkInterceptor
import com.crayon.droidlab.common.core.network.mock.MockInterceptor
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Retrofit 客户端管理类
 *
 * 负责创建、缓存和管理 [Retrofit] 实例，对外提供泛型安全的 API 服务获取接口。
 *
 * 设计要点：
 * - 单例：全局唯一的 [RetrofitClient] 实例（Double-Checked Locking）
 * - 缓存：相同配置的 [Retrofit] 实例会被缓存复用，避免重复构建开销
 * - 依赖 [NetworkConfig] 中的全局配置，需确保 [NetworkConfig.Companion.init] 在使用前完成初始化
 *
 * 典型用法：
 * ```kotlin
 * val service = RetrofitClient.getInstance(context)
 *     .getService(UserApiService::class.java, "main")
 * ```
 */
class RetrofitClient private constructor(private val context: Context) {

    companion object {
        @Volatile
        private var instance: RetrofitClient? = null

        /**
         * 已创建的 Retrofit 实例缓存
         * key 格式："{hostType}_{enableOptimization}_{logLevel}_{jsonConfig}"
         */
        private val retrofitCache = ConcurrentHashMap<String, Retrofit>()

        /**
         * 已创建的 OkHttpClient 实例缓存
         * key 格式："{enableOptimization}_{logLevel}_{poolKey}"
         */
        private val okHttpClientCache = ConcurrentHashMap<String, OkHttpClient>()

        /**
         * 获取 [RetrofitClient] 单例
         *
         * @param context 建议传入 Application Context，避免内存泄漏
         */
        fun getInstance(context: Context): RetrofitClient {
            return instance ?: synchronized(this) {
                instance ?: RetrofitClient(context.applicationContext).also { instance = it }
            }
        }

        /**
         * 清除所有已缓存的 [Retrofit] 和 [OkHttpClient] 实例
         *
         * 一般在切换环境（如从测试域名切换到生产域名）时调用。
         */
        fun clearCache() {
            retrofitCache.clear()
            okHttpClientCache.clear()
        }
        val DEFAULT_JSON = Json {
            /** 忽略服务器多余字段 */
            ignoreUnknownKeys = true
            
            /** null 不写入 JSON */
            explicitNulls = false
            
            /** 容错 JSON */
            isLenient = true
            
            /** 默认值支持 */
            encodeDefaults = true
            
            /** 防止接口返回 null 崩溃 */
            coerceInputValues = true
        }
    }

    // ----------------------------- OkHttpClient 构建 -----------------------------

    /**
     * 获取 [OkHttpClient] 实例（带缓存，相同配置复用同一个客户端）
     *
     * @param enableOptimization 是否启用优化功能（HttpDns、本地缓存、无网络拦截）。
     *                           内网或纯测试场景可设为 false 以简化配置。
     * @param logLevel           日志级别，传 null 时使用 [NetworkConfig.logLevel] 中的全局配置。
     *                           生产环境建议 [HttpLoggingInterceptor.Level.NONE]。
     */
    private fun getOkHttpClient(
        enableOptimization: Boolean = true,
        logLevel: HttpLoggingInterceptor.Level? = null
    ): OkHttpClient {
        val config = NetworkConfig.getInstance()
        val resolvedLogLevel = logLevel ?: config.logLevel
        val cacheKey = "${enableOptimization}_${resolvedLogLevel.name}_${config.maxIdleConnections}_${config.keepAliveDuration}"

        return okHttpClientCache[cacheKey] ?: synchronized(okHttpClientCache) {
            okHttpClientCache[cacheKey] ?: createOkHttpClient(enableOptimization, resolvedLogLevel, config)
                .also { okHttpClientCache[cacheKey] = it }
        }
    }

    private fun createOkHttpClient(
        enableOptimization: Boolean,
        logLevel: HttpLoggingInterceptor.Level,
        config: NetworkConfig
    ): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = logLevel
        }

        return OkHttpClient.Builder().apply {
            // ---- 超时配置 ----
            connectTimeout(config.connectTimeout, TimeUnit.SECONDS)
            writeTimeout(config.writeTimeout, TimeUnit.SECONDS)
            readTimeout(config.readTimeout, TimeUnit.SECONDS)

            // ---- 连接池配置 ----
            connectionPool(ConnectionPool(config.maxIdleConnections, config.keepAliveDuration, TimeUnit.SECONDS))

            // ---- SSL 配置（仅开发/测试环境使用，生产环境应使用正规证书）----
            if (config.isDebug) {
                TrustAllCerts.createSSLSocketFactory()?.let { factory ->
                    sslSocketFactory(factory, TrustAllCerts())
                }
                hostnameVerifier(TrustAllCerts.TrustAllHostnameVerifier())
            }

            // ---- 性能监控 ----
            // 每个请求独立创建监听器实例，记录 DNS/TCP/TLS/响应各阶段耗时
            eventListenerFactory(OkHttpEventListener.FACTORY)

            // ---- Cookie 管理 ----
            config.cookieJar?.let { cookieJar(it) }

            // ---- Mock 拦截器（仅 Debug 环境生效，在请求发出前拦截并返回 Mock 数据）----
            if (config.isDebug) {
//                addInterceptor(MockInterceptor(listOf(TrendingMockHandler())))
            }

            // ---- 日志拦截器（放最后，能看到最终发出的完整请求和收到的原始响应）----
            addInterceptor(loggingInterceptor)

            // ---- 可选优化功能 ----
            if (enableOptimization) {
                // 本地磁盘缓存：50MB，结合 NoNetworkInterceptor 实现离线读缓存
                val cacheDir = File(context.cacheDir, "http_cache")
                cache(Cache(cacheDir, config.cacheMaxSize))

                // 无网络时自动降级使用缓存
                addInterceptor(NoNetworkInterceptor(context))
            }

            // ---- 业务自定义拦截器（如 Token 注入、统一错误处理等）----
            config.interceptors.forEach { addInterceptor(it) }

        }.build()
    }

    // ----------------------------- Retrofit 构建 -----------------------------



    private fun createRetrofit(
        hostType: String,
        enableOptimization: Boolean,
        logLevel: HttpLoggingInterceptor.Level?,
        json: Json = DEFAULT_JSON
    ): Retrofit {
        val baseUrl = NetworkConfig.getInstance().getBaseUrl(hostType)
            ?: throw IllegalArgumentException(
                "No baseUrl registered for hostType='$hostType'. " +
                        "Please call NetworkConfig.init { baseUrl(\"$hostType\", \"https://...\") } first."
            )


        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(getOkHttpClient(enableOptimization, logLevel))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    // ----------------------------- 对外 API -----------------------------

    /**
     * 获取 API 服务接口实例（带缓存，相同参数不会重复创建 Retrofit）
     *
     * @param T                  API 服务接口类型，需继承自 [ApiService]
     * @param serviceClass       API 服务接口的 Class 对象
     * @param hostType           业务域名标识（与 [NetworkConfig] 中注册的 key 对应）
     * @param enableOptimization 是否启用 DNS、缓存等优化，默认 true
     * @param logLevel           自定义日志级别，为 null 时沿用全局配置
     * @return                   由 Retrofit 动态代理生成的 API 服务实例
     */
    fun <T : ApiService> getService(
        serviceClass: Class<T>,
        hostType: String,
        enableOptimization: Boolean = true,
        logLevel: HttpLoggingInterceptor.Level? = null,
        json: Json = DEFAULT_JSON
    ): T {
        // cacheKey 包含所有影响 Retrofit 实例的参数，包括 json 配置
        val cacheKey = "${hostType}_${enableOptimization}_${logLevel?.name ?: "default"}_${json.hashCode()}"
        
        // 双重检查锁,保证原子操作
        val retrofit = retrofitCache[cacheKey] ?: synchronized(retrofitCache) {
            retrofitCache[cacheKey] ?: createRetrofit(hostType, enableOptimization, logLevel, json)
                .also { retrofitCache[cacheKey] = it }
        }

        return retrofit.create(serviceClass)
    }

    /**
     * 移除指定 hostType 相关的所有缓存 Retrofit 实例
     *
     * 适用于运行时动态修改某个域名的 BaseUrl 后，需要刷新对应实例的场景。
     *
     * @param hostType 要清除缓存的业务域名标识
     */
    fun removeCacheForHost(hostType: String) {
        retrofitCache.keys.removeAll { it.startsWith(hostType) }
    }
}