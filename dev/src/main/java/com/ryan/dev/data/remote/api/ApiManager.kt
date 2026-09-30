package com.ryan.dev.data.remote.api

import com.ryan.dev.common.network.ApiService
import com.ryan.dev.common.network.NetworkConfig
import com.ryan.dev.common.network.RetrofitClient
import com.ryan.dev.common.utils.AppManager
import com.ryan.dev.data.remote.repository.PoetryRepository
import okhttp3.logging.HttpLoggingInterceptor

private const val POETRY_HOST = "POETRY_HOST"
private const val WAN_ANDROID_HOST = "WAN_ANDROID_HOST"
private const val DEVELOPER_HOST = "DEVELOPER_HOST"
private const val TRENDING_HOST = "TRENDING_HOST"
const val BROWSER_UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/99.0.4844.84 Safari/537.36"

const val HEADER_USER_AGENT: String = "User-Agent: $BROWSER_UA"
object ApiManager {
    private val baseHostMap = mapOf(
        POETRY_HOST to "https://v2.jinrishici.com/",
        WAN_ANDROID_HOST to "https://wanandroid.com/",
        DEVELOPER_HOST to "https://raw.giteeusercontent.com/li-2931378099/DroidLabServer/raw/main/",
        TRENDING_HOST to "https://news.orz.ai/api/v1/",
    )

    private val retrofitClient by lazy {
        RetrofitClient.getInstance(AppManager.app)
    }

    init {
        NetworkConfig.getInstance().addBaseHosts(baseHostMap)
    }

    private inline fun <reified T : ApiService> createApi(host: String): T {
        return retrofitClient.getService(
            T::class.java,
            host,
            enableOptimization = false,
            logLevel = HttpLoggingInterceptor.Level.BASIC
        )
    }

    val wanApi: WanApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createApi(WAN_ANDROID_HOST)
    }

    val trendingApi: TrendingApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createApi(TRENDING_HOST)
    }

    private val poetryApi: PoetryApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createApi(POETRY_HOST)
    }

    /** 诗词数据仓库（懒加载），首次调用诗词方法时自动获取并持久化 Token */
    val poetryRepo: PoetryRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val tokenManager = NetworkConfig.getInstance().tokenManager!!
        tokenManager.registerFetcher(PoetryRepository.TOKEN_NAME) {
            val response = poetryApi.getToken()
            if (response.isSuccess) response.data else null
        }
        PoetryRepository(poetryApi, tokenManager)
    }
    val developerApi: DeveloperApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createApi(DEVELOPER_HOST)
    }
}