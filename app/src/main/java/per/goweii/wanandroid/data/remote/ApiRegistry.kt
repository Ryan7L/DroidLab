package per.goweii.wanandroid.data.remote

import per.goweii.wanandroid.core.network.ApiService
import per.goweii.wanandroid.core.network.NetworkConfig
import per.goweii.wanandroid.core.network.RetrofitClient
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.data.remote.api.DeveloperApi
import per.goweii.wanandroid.data.remote.api.PoetryApi
import per.goweii.wanandroid.data.remote.api.TrendingApi
import per.goweii.wanandroid.data.remote.api.WanApi

/** 桌面端 Chrome User-Agent，用于规避部分第三方接口（如热点新闻）拦截默认 OkHttp UA。 */
const val BROWSER_UA =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/99.0.4844.84 Safari/537.36"

/** Retrofit `@Headers` 注解直接引用的 User-Agent 请求头常量。 */
const val HEADER_USER_AGENT: String = "User-Agent: $BROWSER_UA"

/**
 * Retrofit API Service 统一获取入口。
 *
 * 所有 Host 常量与基础 URL 统一复用 [ApiHosts]，日志级别与缓存优化默认跟随 [NetworkConfig]。
 * 仅负责创建与缓存远程 API 接口，不持有 Repository，避免 `remote ↔ repository` 循环依赖。
 */
object ApiRegistry {

    private val retrofitClient: RetrofitClient
        get() = RetrofitClient.getInstance(AppManager.app)

    private inline fun <reified T : ApiService> createApi(host: String): T =
        retrofitClient.getService(T::class.java, host)

    val wanApi: WanApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createApi(ApiHosts.WAN_ANDROID)
    }

    val trendingApi: TrendingApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createApi(ApiHosts.TRENDING)
    }

    val poetryApi: PoetryApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createApi(ApiHosts.POETRY)
    }

    val developerApi: DeveloperApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createApi(ApiHosts.DEVELOPER)
    }
}
