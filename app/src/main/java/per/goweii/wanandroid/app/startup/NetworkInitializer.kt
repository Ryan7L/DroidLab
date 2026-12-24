package per.goweii.wanandroid.app.startup

import android.content.Context
import androidx.startup.AppInitializer
import androidx.startup.Initializer
import okhttp3.logging.HttpLoggingInterceptor
import per.goweii.wanandroid.data.remote.ApiHosts
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.network.NetworkConfig
import per.goweii.wanandroid.core.network.RetrofitClient
import per.goweii.wanandroid.core.network.cookie.PersistentCookieJar
import per.goweii.wanandroid.core.network.cookie.SharedPrefsCookiePersistor
import per.goweii.wanandroid.core.network.token.TokenManager
import per.goweii.wanandroid.app.runtime.ProcessManager
import per.goweii.wanandroid.BuildConfig
import per.goweii.wanandroid.core.network.cookie.CookieUtils

/**
 * 全局网络层初始化器。
 *
 * 装配新架构 [NetworkConfig]（多 Host 路由、自研 [PersistentCookieJar]、[TokenManager] 与 [NetworkMonitor]），
 * 并将同一个 [PersistentCookieJar] 注入 [CookieUtils] 供 WebView 同步主站 Cookie。
 */
class NetworkInitializer : Initializer<RetrofitClient> {

    override fun create(context: Context): RetrofitClient {
        val appContext = context.applicationContext
        val networkMonitor = AppInitializer.getInstance(appContext)
            .initializeComponent(NetworkMonitorInitializer::class.java)

        val cookieJar = PersistentCookieJar(SharedPrefsCookiePersistor(appContext))
        val tokenManager = TokenManager(appContext)

        NetworkConfig.init {
            baseUrl(ApiHosts.WAN_ANDROID, ApiHosts.WAN_ANDROID_BASE_URL)
            baseUrl(ApiHosts.POETRY, ApiHosts.POETRY_BASE_URL)
            baseUrl(ApiHosts.TRENDING, ApiHosts.TRENDING_BASE_URL)
            baseUrl(ApiHosts.DEVELOPER, ApiHosts.DEVELOPER_BASE_URL)
            cookieJar(cookieJar)
            tokenManager(tokenManager) {
                ApiHosts.POETRY_HOST withHeader ApiHosts.POETRY_TOKEN_HEADER named ApiHosts.POETRY_TOKEN_NAME
            }
            networkMonitor(networkMonitor)
            debug(BuildConfig.DEBUG)
            logLevel(
                if (BuildConfig.DEBUG) {
                    HttpLoggingInterceptor.Level.BODY
                } else {
                    HttpLoggingInterceptor.Level.NONE
                },
            )
        }

        if (ProcessManager.isMainProcess(appContext)) {
            CookieUtils.init(cookieJar)
        }

        return RetrofitClient.getInstance(appContext).also {
            AppLogger.d("NetworkInitializer completed", tag = TAG)
        }
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        LoggerInitializer::class.java,
        NetworkMonitorInitializer::class.java,
    )

    private companion object {
        const val TAG = "NetworkInitializer"
    }
}
