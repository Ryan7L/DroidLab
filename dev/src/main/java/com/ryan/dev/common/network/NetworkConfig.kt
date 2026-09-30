package com.ryan.dev.common.network

import com.ryan.dev.common.network.NetworkConfig.Companion.getInstance
import com.ryan.dev.common.network.NetworkConfig.Companion.init
import com.ryan.dev.common.network.cookie.PersistentCookieJar
import com.ryan.dev.common.network.token.TokenManager
import okhttp3.Interceptor
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.ConcurrentHashMap

/**
 * 全局网络配置单例
 *
 * 负责集中管理 OkHttp/Retrofit 的所有可调参数，包括：
 * - 多 BaseUrl 映射（支持按业务模块区分域名）
 * - Cookie 持久化
 * - 日志级别
 * - 超时时长
 * - 全局拦截器
 *
 * 必须在 Application.onCreate() 中通过 [init] 完成初始化后，方可调用 [getInstance]。
 *
 * 典型用法：
 * ```kotlin
 * NetworkConfig.init {
 *     baseUrl("main", "https://www.wanandroid.com/")
 *     cookieJar(persistentCookieJar)
 *     logLevel(HttpLoggingInterceptor.Level.BODY)
 *     connectTimeout(15)
 * }
 * ```
 */
class NetworkConfig private constructor(
    /** 域名映射表，key 为业务标识，value 为完整 BaseUrl */
    private val baseHostMap: ConcurrentHashMap<String, String>,
    /** 自定义持久化 Cookie 管理器，传 null 则不启用 Cookie */
    val cookieJar: PersistentCookieJar?,
    /** 诗词 API Token 管理器，传 null 则不注入 Token */
    val tokenManager: TokenManager?,
    /** OkHttp 日志拦截器级别，生产环境建议使用 NONE */
    val logLevel: HttpLoggingInterceptor.Level,
    /** TCP 连接超时（秒） */
    val connectTimeout: Long,
    /** 读取响应超时（秒） */
    val readTimeout: Long,
    /** 写入请求超时（秒） */
    val writeTimeout: Long,
    /** 全局自定义拦截器列表，按添加顺序依次执行 */
    val interceptors: List<Interceptor>,
    /** 是否为调试模式 */
    val isDebug: Boolean,
    /** 连接池最大空闲连接数 */
    val maxIdleConnections: Int,
    /** 连接池空闲连接存活时间（秒） */
    val keepAliveDuration: Long,
    /** HTTP 缓存最大大小（字节），默认 50MB */
    val cacheMaxSize: Long,
) {

    companion object {
        @Volatile
        private var instance: NetworkConfig? = null

        /**
         * 获取全局 NetworkConfig 实例
         *
         * @throws IllegalStateException 若未调用 [init] 进行初始化
         */
        fun getInstance(): NetworkConfig {
            return instance ?: throw IllegalStateException(
                "NetworkConfig is not initialized. Call NetworkConfig.init { ... } in Application.onCreate()."
            )
        }

        /**
         * 初始化网络配置（只会执行一次，重复调用无效）
         *
         * @param builder DSL 配置块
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

        /** 判断配置是否已完成初始化 */
        fun isInitialized(): Boolean = instance != null
    }

    // ----------------------------- BaseUrl 管理 -----------------------------

    /**
     * 根据 hostName 获取对应的 BaseUrl
     *
     * @param hostName 业务域名标识
     * @return 对应的 BaseUrl，不存在时返回 null
     */
    fun getBaseUrl(hostName: String): String? = baseHostMap[hostName]

    /**
     * 动态新增或更新单个 BaseUrl 映射
     *
     * @throws IllegalArgumentException hostName 或 baseUrl 为空时抛出
     */
    fun addBaseHost(hostName: String, baseUrl: String) {
        require(hostName.isNotEmpty()) { "hostName cannot be empty" }
        require(baseUrl.isNotEmpty()) { "baseUrl cannot be empty" }
        baseHostMap[hostName] = baseUrl
    }

    /**
     * 批量新增或更新 BaseUrl 映射
     *
     * 忽略 map 中 key 或 value 为空的条目。
     *
     * @throws IllegalArgumentException map 为空时抛出
     */
    fun addBaseHosts(map: Map<String, String>) {
        require(map.isNotEmpty()) { "map cannot be empty" }
        map.forEach { (key, value) ->
            if (key.isNotEmpty() && value.isNotEmpty()) {
                baseHostMap[key] = value
            }
        }
    }

    /**
     * 按 hostName 移除 BaseUrl 映射
     *
     * @throws IllegalArgumentException hostName 为空时抛出
     */
    fun removeBaseHostByName(hostName: String) {
        require(hostName.isNotEmpty()) { "hostName cannot be empty" }
        baseHostMap.remove(hostName)
    }

    /**
     * 按 BaseUrl 的值移除映射（可能同时移除多个同值条目）
     *
     * @throws IllegalArgumentException url 为空时抛出
     */
    fun removeBaseHostByUrl(url: String) {
        require(url.isNotEmpty()) { "url cannot be empty" }
        baseHostMap.entries.removeAll { it.value == url }
    }

    /** 获取当前所有 BaseUrl 映射的不可变副本 */
    fun getAllHosts(): Map<String, String> = baseHostMap.toMap()

    // ----------------------------- Builder -----------------------------

    /**
     * [NetworkConfig] 的建造者，通过 DSL 风格链式配置网络参数
     */
    class Builder {
        private val baseUrlMap: ConcurrentHashMap<String, String> = ConcurrentHashMap()
        private var cookieJar: PersistentCookieJar? = null
        private var tokenManager: TokenManager? = null
        private var logLevel: HttpLoggingInterceptor.Level = HttpLoggingInterceptor.Level.NONE
        private var connectTimeout: Long = 15L
        private var readTimeout: Long = 15L
        private var writeTimeout: Long = 15L
        private val interceptors: MutableList<Interceptor> = mutableListOf()
        private var isDebug: Boolean = false
        private var maxIdleConnections: Int = 8
        private var keepAliveDuration: Long = 10L
        private var cacheMaxSize: Long = 50 * 1024 * 1024L

        /** 设置自定义 Cookie 持久化管理器 */
        fun cookieJar(cookieJar: PersistentCookieJar) = apply { this.cookieJar = cookieJar }

        /** 设置诗词 API Token 管理器 */
        fun tokenManager(tokenManager: TokenManager) = apply { this.tokenManager = tokenManager }

        /** 批量设置 BaseUrl 映射（会覆盖已有同名条目） */
        fun baseUrl(baseUrlMap: HashMap<String, String>) = apply {
            this.baseUrlMap.putAll(baseUrlMap)
        }

        /** 新增单个 BaseUrl 映射 */
        fun baseUrl(hostName: String, baseUrl: String) = apply {
            this.baseUrlMap[hostName] = baseUrl
        }

        /** 设置日志级别，生产环境建议 [HttpLoggingInterceptor.Level.NONE] */
        fun logLevel(logLevel: HttpLoggingInterceptor.Level) = apply { this.logLevel = logLevel }

        /**
         * 设置 TCP 连接超时（秒）
         *
         * @throws IllegalArgumentException timeout ≤ 0 时抛出
         */
        fun connectTimeout(timeout: Long) = apply {
            require(timeout > 0) { "connectTimeout must be positive" }
            this.connectTimeout = timeout
        }

        /**
         * 设置读取响应超时（秒）
         *
         * @throws IllegalArgumentException timeout ≤ 0 时抛出
         */
        fun readTimeout(timeout: Long) = apply {
            require(timeout > 0) { "readTimeout must be positive" }
            this.readTimeout = timeout
        }

        /**
         * 设置写入请求超时（秒）
         *
         * @throws IllegalArgumentException timeout ≤ 0 时抛出
         */
        fun writeTimeout(timeout: Long) = apply {
            require(timeout > 0) { "writeTimeout must be positive" }
            this.writeTimeout = timeout
        }

        /** 追加一个全局自定义拦截器 */
        fun addInterceptor(interceptor: Interceptor) = apply { this.interceptors.add(interceptor) }

        /** 标记当前为调试环境，启用 TrustAllCerts 等调试特性 */
        fun debug(debug: Boolean) = apply { isDebug = debug }

        /**
         * 设置连接池参数
         *
         * @param maxIdleConnections 最大空闲连接数，默认 8
         * @param keepAliveSeconds   空闲连接存活时间（秒），默认 10
         */
        fun connectionPool(maxIdleConnections: Int = 8, keepAliveSeconds: Long = 10L) = apply {
            require(maxIdleConnections > 0) { "maxIdleConnections must be positive" }
            require(keepAliveSeconds > 0) { "keepAliveSeconds must be positive" }
            this.maxIdleConnections = maxIdleConnections
            this.keepAliveDuration = keepAliveSeconds
        }

        /**
         * 设置 HTTP 缓存最大大小
         *
         * @param maxSizeBytes 缓存大小（字节），默认 50MB
         */
        fun cacheMaxSize(maxSizeBytes: Long) = apply {
            require(maxSizeBytes >= 0) { "cacheMaxSize must be non-negative" }
            this.cacheMaxSize = maxSizeBytes
        }

        /** 构建 [NetworkConfig] 实例 */
        fun build(): NetworkConfig = NetworkConfig(
            baseHostMap = baseUrlMap,
            cookieJar = cookieJar,
            tokenManager = tokenManager,
            logLevel = logLevel,
            connectTimeout = connectTimeout,
            readTimeout = readTimeout,
            writeTimeout = writeTimeout,
            interceptors = interceptors.toList(),
            isDebug = isDebug,
            maxIdleConnections = maxIdleConnections,
            keepAliveDuration = keepAliveDuration,
            cacheMaxSize = cacheMaxSize
        )
    }
}