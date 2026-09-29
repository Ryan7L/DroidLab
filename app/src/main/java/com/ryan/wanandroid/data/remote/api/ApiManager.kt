package com.ryan.wanandroid.data.remote.api

import com.ryan.wanandroid.core.network.ApiService
import com.ryan.wanandroid.core.network.NetworkConfig
import com.ryan.wanandroid.core.network.RetrofitClient
import com.ryan.wanandroid.common.utils.AppContextHolder
import com.ryan.wanandroid.common.utils.AppManager
import okhttp3.logging.HttpLoggingInterceptor

private const val POETRY_HOST = "POETRY_HOST"
private const val WAN_ANDROID_HOST = "WAN_ANDROID_HOST"
private const val DEVELOPER_HOST = "DEVELOPER_HOST"
private const val TRENDING_HOST = "TRENDING_HOST"

object ApiManager {
    private val baseHostMap = mapOf(
        POETRY_HOST to "https://api.songzixian.com/api/",
        WAN_ANDROID_HOST to "https://wanandroid.com/",
        DEVELOPER_HOST to "https://gitee.com/goweii/WanAndroidServer/raw/master/",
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

    val developerApi: DeveloperApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createApi(DEVELOPER_HOST)
    }
    
    val trendingApi: TrendingApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createApi(TRENDING_HOST)
    }

    val poetryApi: PoetryApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createApi(POETRY_HOST)
    }
}