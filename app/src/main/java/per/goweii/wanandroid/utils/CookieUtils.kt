package per.goweii.wanandroid.utils

import android.content.Context
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import per.goweii.wanandroid.network.cookie.PersistentCookieJar
import per.goweii.wanandroid.network.cookie.SharedPrefsCookiePersistor

/**
 * 统一 Cookie 访问入口：底层与新网络层 [per.goweii.wanandroid.network.NetworkConfig] 共用同一个
 * [PersistentCookieJar] 实例，保证新旧网络层（Retrofit / RxHttp / WebView）登录态实时互通。
 */
object CookieUtils {
    lateinit var cookieJar: PersistentCookieJar
        private set

    fun init(context: Context) {
        if (!this::cookieJar.isInitialized) {
            cookieJar = PersistentCookieJar(SharedPrefsCookiePersistor(context.applicationContext))
        }
    }

    fun init(sharedCookieJar: PersistentCookieJar) {
        cookieJar = sharedCookieJar
    }

    fun loadForUrl(url: String): MutableList<Cookie> {
        if (url.isBlank() || !this::cookieJar.isInitialized) {
            return arrayListOf()
        }
        return cookieJar.loadForRequest(url.toHttpUrl()).toMutableList()
    }
}
