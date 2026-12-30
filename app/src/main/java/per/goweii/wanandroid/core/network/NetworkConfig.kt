package per.goweii.wanandroid.core.network

import per.goweii.wanandroid.BuildConfig
import per.goweii.wanandroid.core.network.cookie.PersistentCookieJar
import per.goweii.wanandroid.core.network.interceptor.TokenInterceptor
import per.goweii.wanandroid.core.network.mock.MockHandler
import per.goweii.wanandroid.core.network.token.TokenManager
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.ConcurrentHashMap

/**
 * 全局网络配置单例。
 *
 * 集中管理 OkHttp / Retrofit 的基础配置，包括：
 * - 多 Host BaseUrl 映射
 * - Cookie 持久化与 Token 自动注入
 * - 全局 [NetworkMonitor] 复用
 * - `kotlinx.serialization` 默认 [Json] 实例
 * - 超时、连接池、磁盘缓存与调试期 Mock / 日志级别
 *
 * 建议在 `Application.onCreate()` 中调用 [init] 完成初始化后再使用 [RetrofitClient]。
 *
 * 示例：
 * ```kotlin
 * NetworkConfig.init {
 *     baseUrl("wanandroid", "https://www.wanandroid.com/")
 *     baseUrl("poetry", "https://v2.jinrishici.com/")
 *     cookieJar(PersistentCookieJar(SharedPrefsCookiePersistor(this@WanApplication)))
 *     tokenManager(tokenManager) {
 *         "v2.jinrishici.com" withHeader "X-User-Token" named "poetry"
 *     }
 *     networkMonitor(appNetworkMonitor)
 *     debug(BuildConfig.DEBUG)
 *     logLevel(HttpLoggingInterceptor.Level.BASIC) // 仅输出不含参数的诊断摘要
 * }
 * ```
 */
class NetworkConfig private constructor(
    private val baseUrlMap: ConcurrentHashMap<String, String>,
    val cookieJar: PersistentCookieJar?,
    val tokenManager: TokenManager?,
    val tokenMappings: List<TokenInterceptor.TokenMapping>,
    val networkMonitor: NetworkMonitor?,
    val mockHandlers: List<MockHandler>,
    val defaultJson: Json,
    val logLevel: HttpLoggingInterceptor.Level,
    /** 连接超时（秒）。 */
    val connectTimeout: Long,
    /** 读取超时（秒）。 */
    val readTimeout: Long,
    /** 写入超时（秒）。 */
    val writeTimeout: Long,
    val interceptors: List<Interceptor>,
    val networkInterceptors: List<Interceptor>,
    val isDebug: Boolean,
    /** OkHttp 连接池最大空闲连接数。 */
    val maxIdleConnections: Int,
    /** OkHttp 连接池空闲连接保活时长（秒）。 */
    val keepAliveDuration: Long,
    /** HTTP 磁盘缓存最大容量（字节），0 表示禁用磁盘缓存。 */
    val cacheMaxSize: Long,
) {

    companion object {
        /** 默认宽容 JSON 解析配置：忽略未知字段并将异常/空值回退为默认值，兼容第三方接口演进。 */
        val DEFAULT_JSON: Json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            isLenient = true
            encodeDefaults = true
            coerceInputValues = true
        }

        @Volatile
        private var instance: NetworkConfig? = null

        /**
         * 获取全局 [NetworkConfig] 实例。
         *
         * @throws IllegalStateException 未调用 [init] 初始化时抛出
         */
        fun getInstance(): NetworkConfig = instance ?: throw IllegalStateException(
            "NetworkConfig is not initialized. Call NetworkConfig.init { ... } in Application.onCreate().",
        )

        /**
         * 初始化全局网络配置（幂等，仅首次调用生效）。
         */
        fun init(builder: Builder.() -> Unit) {
            if (instance == null) {
                synchronized(this) {
                    if (instance == null) {
                        instance = Builder().apply(builder).build()
                    }
                }
            }
        }

        fun isInitialized(): Boolean = instance != null
    }

    // ----------------------------- BaseUrl 管理 -----------------------------

    fun getBaseUrl(hostName: String): String? = baseUrlMap[hostName]

    fun addBaseHost(hostName: String, baseUrl: String) {
        require(hostName.isNotBlank()) { "hostName cannot be blank" }
        require(baseUrl.isNotBlank()) { "baseUrl cannot be blank" }
        baseUrlMap[hostName] = baseUrl
    }

    fun addBaseHosts(map: Map<String, String>) {
        require(map.isNotEmpty()) { "map cannot be empty" }
        map.forEach { (hostName, baseUrl) ->
            if (hostName.isNotBlank() && baseUrl.isNotBlank()) {
                baseUrlMap[hostName] = baseUrl
            }
        }
    }

    fun removeBaseHostByName(hostName: String) {
        require(hostName.isNotBlank()) { "hostName cannot be blank" }
        baseUrlMap.remove(hostName)
    }

    fun removeBaseHostByUrl(url: String) {
        require(url.isNotBlank()) { "url cannot be blank" }
        baseUrlMap.entries.removeAll { it.value == url }
    }

    fun getAllHosts(): Map<String, String> = baseUrlMap.toMap()

    // ----------------------------- Builder -----------------------------

    class Builder {
        private val baseUrlMap: ConcurrentHashMap<String, String> = ConcurrentHashMap()
        private var cookieJar: PersistentCookieJar? = null
        private var tokenManager: TokenManager? = null
        private val tokenMappings: MutableList<TokenInterceptor.TokenMapping> = mutableListOf()
        private var networkMonitor: NetworkMonitor? = null
        private val mockHandlers: MutableList<MockHandler> = mutableListOf()
        private var defaultJson: Json = DEFAULT_JSON
        private var logLevel = HttpLoggingInterceptor.Level.BASIC
        private var connectTimeout: Long = 15L
        private var readTimeout: Long = 15L
        private var writeTimeout: Long = 15L
        private val interceptors: MutableList<Interceptor> = mutableListOf()
        private val networkInterceptors: MutableList<Interceptor> = mutableListOf()
        private var isDebug: Boolean = BuildConfig.DEBUG
        private var maxIdleConnections: Int = 8
        private var keepAliveDuration: Long = 5L * 60L // 5 分钟（与 OkHttp 默认一致）
        private var cacheMaxSize: Long = 20L * 1024L * 1024L

        fun cookieJar(cookieJar: PersistentCookieJar) = apply { this.cookieJar = cookieJar }

        /**
         * 配置 [TokenManager]，可选同时声明 Host -> Header 的自动注入规则。
         */
        fun tokenManager(
            tokenManager: TokenManager,
            mappings: (TokenInterceptor.Builder.() -> Unit)? = null,
        ) = apply {
            this.tokenManager = tokenManager
            if (mappings != null) {
                this.tokenMappings.addAll(TokenInterceptor.Builder().apply(mappings).build())
            }
        }

        /** 复用应用级 [NetworkMonitor]，供 [per.goweii.wanandroid.core.network.interceptor.NoNetworkInterceptor] 使用 */
        fun networkMonitor(networkMonitor: NetworkMonitor) = apply {
            this.networkMonitor = networkMonitor
        }

        /** 注册调试期本地 Mock 处理器 */
        fun addMockHandler(handler: MockHandler) = apply { this.mockHandlers.add(handler) }

        fun mockHandlers(handlers: List<MockHandler>) = apply {
            this.mockHandlers.clear()
            this.mockHandlers.addAll(handlers)
        }

        /** 自定义默认 `kotlinx.serialization` [Json] 配置 */
        fun defaultJson(json: Json) = apply { this.defaultJson = json }

        fun baseUrl(baseUrlMap: Map<String, String>) = apply {
            this.baseUrlMap.putAll(baseUrlMap)
        }

        fun baseUrl(hostName: String, baseUrl: String) = apply {
            this.baseUrlMap[hostName] = baseUrl
        }

        fun logLevel(logLevel: HttpLoggingInterceptor.Level) = apply { this.logLevel = logLevel }

        fun connectTimeout(timeoutSeconds: Long) = apply {
            require(timeoutSeconds > 0) { "connectTimeout must be positive" }
            this.connectTimeout = timeoutSeconds
        }

        fun readTimeout(timeoutSeconds: Long) = apply {
            require(timeoutSeconds > 0) { "readTimeout must be positive" }
            this.readTimeout = timeoutSeconds
        }

        fun writeTimeout(timeoutSeconds: Long) = apply {
            require(timeoutSeconds > 0) { "writeTimeout must be positive" }
            this.writeTimeout = timeoutSeconds
        }

        fun addInterceptor(interceptor: Interceptor) = apply { this.interceptors.add(interceptor) }

        fun addNetworkInterceptor(interceptor: Interceptor) = apply {
            this.networkInterceptors.add(interceptor)
        }

        fun debug(debug: Boolean) = apply { this.isDebug = debug }

        fun connectionPool(maxIdleConnections: Int = 8, keepAliveSeconds: Long = 300L) = apply {
            require(maxIdleConnections > 0) { "maxIdleConnections must be positive" }
            require(keepAliveSeconds > 0) { "keepAliveSeconds must be positive" }
            this.maxIdleConnections = maxIdleConnections
            this.keepAliveDuration = keepAliveSeconds
        }

        fun cacheMaxSize(maxSizeBytes: Long) = apply {
            require(maxSizeBytes >= 0) { "cacheMaxSize must be non-negative" }
            this.cacheMaxSize = maxSizeBytes
        }

        fun build(): NetworkConfig = NetworkConfig(
            baseUrlMap = ConcurrentHashMap(baseUrlMap),
            cookieJar = cookieJar,
            tokenManager = tokenManager,
            tokenMappings = tokenMappings.toList(),
            networkMonitor = networkMonitor,
            mockHandlers = mockHandlers.toList(),
            defaultJson = defaultJson,
            logLevel = safeLogLevel(isDebug, logLevel),
            connectTimeout = connectTimeout,
            readTimeout = readTimeout,
            writeTimeout = writeTimeout,
            interceptors = interceptors.toList(),
            networkInterceptors = networkInterceptors.toList(),
            isDebug = isDebug,
            maxIdleConnections = maxIdleConnections,
            keepAliveDuration = keepAliveDuration,
            cacheMaxSize = cacheMaxSize,
        )
    }
}

/** 包括按客户端覆盖的级别在内，最多允许输出耗时、接口标识和状态。 */
internal fun safeLogLevel(debug: Boolean, requested: HttpLoggingInterceptor.Level): HttpLoggingInterceptor.Level =
    if (BuildConfig.DEBUG && debug && requested != HttpLoggingInterceptor.Level.NONE) {
        HttpLoggingInterceptor.Level.BASIC
    } else {
        HttpLoggingInterceptor.Level.NONE
    }
