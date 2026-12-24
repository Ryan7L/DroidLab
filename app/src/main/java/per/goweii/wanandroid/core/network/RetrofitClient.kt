package per.goweii.wanandroid.core.network

import android.content.Context
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.network.event.OkHttpEventListener
import per.goweii.wanandroid.core.network.event.OkHttpEventMonitor
import per.goweii.wanandroid.core.network.interceptor.NoNetworkInterceptor
import per.goweii.wanandroid.core.network.interceptor.TokenInterceptor
import per.goweii.wanandroid.core.network.mock.MockInterceptor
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
 * Retrofit 与 OkHttp 客户端统一管理单例。
 *
 * 设计要点：
 * - **共享基础连接池与缓存**：维护唯一底层 [baseOkHttpClient] 与唯一 `http_cache` [Cache] 实例，
 *   所有派生客户端通过 `baseOkHttpClient.newBuilder()` 复用 `ConnectionPool` / `Dispatcher`，
 *   杜绝多个 `OkHttpClient` 并发操作同一 `DiskLruCache` 目录导致的缓存损坏。
 * - **开放共享客户端给 Coil 3**：通过 [getSharedOkHttpClient] 复用底层连接池（不含 API JSON 缓存），
 *   避免图片加载器与接口请求各自维护连接池。
 * - **拦截器顺序正确**：`Mock` -> `NoNetwork` -> `Token` -> 自定义拦截器 -> `HttpLoggingInterceptor`，
 *   确保日志输出完整反映注入后的 Token Header 与离线缓存策略。
 * - **安全合规**：移除不安全的自定义 `TrustAllCerts`，Debug 抓包改由 `res/xml/network_security_config.xml`
 *   的 `<debug-overrides>` 声明式管理，Release 包零安全扫描风险。
 */
class RetrofitClient private constructor(private val appContext: Context) {

    private val retrofitCache = ConcurrentHashMap<String, Retrofit>()
    private val okHttpClientCache = ConcurrentHashMap<String, OkHttpClient>()

    /** 单例 HTTP 磁盘缓存，确保同一目录仅由一个 Cache 实例持有 */
    private val sharedHttpCache: Cache? by lazy {
        val maxSize = NetworkConfig.getInstance().cacheMaxSize
        if (maxSize > 0L) {
            Cache(File(appContext.cacheDir, HTTP_CACHE_DIR), maxSize)
        } else {
            null
        }
    }

    /** 复用全局 NetworkMonitor；若未配置则惰性创建单例回退 */
    private val sharedNetworkMonitor: NetworkMonitor by lazy {
        NetworkConfig.getInstance().networkMonitor ?: NetworkMonitor(appContext)
    }

    /** 共享底层 OkHttpClient（提供统一 ConnectionPool、Dispatcher、超时、CookieJar 与事件监控） */
    private val baseOkHttpClient: OkHttpClient by lazy {
        val config = NetworkConfig.getInstance()
        OkHttpClient.Builder().apply {
            connectTimeout(config.connectTimeout, TimeUnit.SECONDS)
            readTimeout(config.readTimeout, TimeUnit.SECONDS)
            writeTimeout(config.writeTimeout, TimeUnit.SECONDS)
            connectionPool(
                ConnectionPool(
                    config.maxIdleConnections,
                    config.keepAliveDuration,
                    TimeUnit.SECONDS,
                ),
            )
            eventListenerFactory(OkHttpEventListener.FACTORY)
            config.cookieJar?.let { cookieJar(it) }
        }.build()
    }

    companion object {
        private const val HTTP_LOG_TAG = "OkHttp"
        private const val HTTP_CACHE_DIR = "http_cache"

        @Volatile
        private var instance: RetrofitClient? = null

        val DEFAULT_JSON: Json
            get() = if (NetworkConfig.isInitialized()) {
                NetworkConfig.getInstance().defaultJson
            } else {
                NetworkConfig.DEFAULT_JSON
            }

        fun getInstance(context: Context): RetrofitClient =
            instance ?: synchronized(this) {
                instance ?: RetrofitClient(context.applicationContext).also { instance = it }
            }

        /**
         * 设置全局 OkHttp 请求耗时监控回调。
         */
        fun setEventMonitor(monitor: OkHttpEventMonitor?) {
            OkHttpEventListener.setMonitor(monitor)
        }
    }

    /**
     * 获取共享底层 [OkHttpClient]（可直接传递给 Coil 3 的 `OkHttpNetworkFetcherFactory` 复用连接池）。
     */
    fun getSharedOkHttpClient(): OkHttpClient = baseOkHttpClient

    /**
     * 获取派生配置的 [OkHttpClient]（带缓存，复用 [baseOkHttpClient] 的连接池与线程池）。
     */
    fun getOkHttpClient(
        enableOptimization: Boolean = true,
        logLevel: HttpLoggingInterceptor.Level? = null,
    ): OkHttpClient {
        val config = NetworkConfig.getInstance()
        val resolvedLogLevel = logLevel ?: config.logLevel
        val cacheKey = "${enableOptimization}_${resolvedLogLevel.name}"

        return okHttpClientCache[cacheKey] ?: synchronized(okHttpClientCache) {
            okHttpClientCache[cacheKey] ?: createDerivedOkHttpClient(
                enableOptimization = enableOptimization,
                logLevel = resolvedLogLevel,
                config = config,
            ).also { okHttpClientCache[cacheKey] = it }
        }
    }

    private fun createDerivedOkHttpClient(
        enableOptimization: Boolean,
        logLevel: HttpLoggingInterceptor.Level,
        config: NetworkConfig,
    ): OkHttpClient {
        return baseOkHttpClient.newBuilder().apply {
            // 1. Debug 期本地 Mock 拦截器（最先执行，命中后直接返回 Mock 响应）
            if (config.isDebug && config.mockHandlers.isNotEmpty()) {
                addInterceptor(MockInterceptor(config.mockHandlers))
            }

            // 2. 磁盘缓存与离线 GET 缓存降级拦截器
            if (enableOptimization) {
                sharedHttpCache?.let { cache(it) }
                addInterceptor(NoNetworkInterceptor(sharedNetworkMonitor))
            }

            // 3. 自动 Token 注入拦截器（当配置了 tokenManager 与映射规则时自动生效）
            val tokenManager = config.tokenManager
            if (tokenManager != null && config.tokenMappings.isNotEmpty()) {
                addInterceptor(TokenInterceptor(tokenManager, config.tokenMappings))
            }

            // 4. 业务自定义应用拦截器
            config.interceptors.forEach { addInterceptor(it) }

            // 5. HTTP 日志拦截器置于应用拦截器链末尾，以完整打印注入后的 Header 与最终请求信息
            if (logLevel != HttpLoggingInterceptor.Level.NONE) {
                val loggingInterceptor = HttpLoggingInterceptor { message ->
                    AppLogger.d(message, tag = HTTP_LOG_TAG)
                }.apply {
                    level = logLevel
                }
                addInterceptor(loggingInterceptor)
            }

            // 6. 自定义网络拦截器
            config.networkInterceptors.forEach { addNetworkInterceptor(it) }
        }.build()
    }

    private fun createRetrofit(
        hostType: String,
        enableOptimization: Boolean,
        logLevel: HttpLoggingInterceptor.Level?,
        json: Json,
    ): Retrofit {
        val baseUrl = NetworkConfig.getInstance().getBaseUrl(hostType)
            ?: throw IllegalArgumentException(
                "No baseUrl registered for hostType='$hostType'. " +
                    "Please call NetworkConfig.init { baseUrl(\"$hostType\", \"https://...\") } first.",
            )

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(getOkHttpClient(enableOptimization, logLevel))
            .addConverterFactory(json.asConverterFactory("application/json; charset=UTF-8".toMediaType()))
            .build()
    }

    /**
     * 获取 API 服务接口实例（带缓存，相同配置不重复构建 Retrofit）。
     */
    fun <T : ApiService> getService(
        serviceClass: Class<T>,
        hostType: String,
        enableOptimization: Boolean = true,
        logLevel: HttpLoggingInterceptor.Level? = null,
        json: Json = DEFAULT_JSON,
    ): T {
        // kotlinx.serialization.Json 未实现结构化 equals/hashCode，用 identityHashCode 区分自定义实例
        val cacheKey = "${hostType}_${enableOptimization}_${logLevel?.name ?: "default"}_${System.identityHashCode(json)}"
        val retrofit = retrofitCache[cacheKey] ?: synchronized(retrofitCache) {
            retrofitCache[cacheKey] ?: createRetrofit(
                hostType = hostType,
                enableOptimization = enableOptimization,
                logLevel = logLevel,
                json = json,
            ).also { retrofitCache[cacheKey] = it }
        }
        return retrofit.create(serviceClass)
    }

    /**
     * Kotlin 泛型实化重载：`retrofitClient.getService<ArticleApiService>("wanandroid")`
     */
    inline fun <reified T : ApiService> getService(
        hostType: String,
        enableOptimization: Boolean = true,
        logLevel: HttpLoggingInterceptor.Level? = null,
        json: Json = DEFAULT_JSON,
    ): T = getService(T::class.java, hostType, enableOptimization, logLevel, json)

    /**
     * 移除指定 [hostType] 相关的全部缓存 [Retrofit] 实例（运行时切换环境后调用）。
     */
    fun removeCacheForHost(hostType: String) {
        val prefix = "${hostType}_"
        retrofitCache.keys.removeAll { it.startsWith(prefix) }
    }

    /**
     * 清除已缓存的 [Retrofit] 与派生 [OkHttpClient] 实例。
     */
    fun clearCache() {
        retrofitCache.clear()
        okHttpClientCache.clear()
    }
}
