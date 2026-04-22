//package com.ryan.wanandroid.datasource.remote.api
//
//import com.crayon.ryan.net.ApiService
//import com.crayon.ryan.net.NetworkConfig
//import com.crayon.ryan.net.RetrofitClient
//import com.ryan.droidlab.core.CoreInit
//import okhttp3.logging.HttpLoggingInterceptor
//
//private const val POETRY_HOST = "POETRY_HOST"
//private const val WAN_ANDROID_HOST = "WAN_ANDROID_HOST"
//private const val DEVELOPER_HOST = "DEVELOPER_HOST"
//object ApiManager {
//    private val baseHostMap = mapOf(
//        POETRY_HOST to "https://v2.jinrishici.com/",
//        WAN_ANDROID_HOST to "https://wanandroid.com/",
//        DEVELOPER_HOST to "https://gitee.com/goweii/WanAndroidServer/raw/master/"
//    )
//
//    private val retrofitClient by lazy {
//        RetrofitClient.getInstance(CoreInit.getInstance().context)
//    }
//
//    init {
//        NetworkConfig.getInstance().addBaseHosts(baseHostMap)
//    }
//
//    private inline fun <reified T : ApiService> createApi(host: String): T {
//        return retrofitClient.getService(
//            T::class.java,
//            host,
//            enableOptimization = false,
//            logLevel = HttpLoggingInterceptor.Level.BASIC
//        )
//    }
//
//    val wanApi: WanApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
//        createApi(WAN_ANDROID_HOST)
//    }
//
//    val developerApi: DeveloperApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
//        createApi(DEVELOPER_HOST)
//    }
//
////    val poetryApi: PoetryApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
////        createApi(POETRY_HOST)
////    }
//}