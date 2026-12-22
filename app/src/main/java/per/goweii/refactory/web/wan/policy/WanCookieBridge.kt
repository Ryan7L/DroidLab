package per.goweii.refactory.web.wan.policy

import android.webkit.CookieManager
import per.goweii.refactory.network.NetworkConfig
import com.crayon.web.browser.WebRequestInterceptor
import com.crayon.web.browser.WebResourceRequestInfo
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * WanAndroid 登录状态在 OkHttp CookieJar 与系统 WebView CookieManager 之间的边界。
 */
object WanCookieBridge {
    private const val WAN_HOST = "www.wanandroid.com"

    /**
     * 只把 WanAndroid 自己的登录 Cookie 同步到 WebView；仅在主文档加载前调用。
     */
    fun syncToWebView(url: String?) {
        if (url.isNullOrBlank() || !NetworkConfig.isInitialized()) return
        val httpUrl = url.toHttpUrlOrNull() ?: return
        // 严格限定主站 host，避免将 WanAndroid 登录凭据泄露到任何第三方站点。
        if (!httpUrl.host.equals(WAN_HOST, ignoreCase = true)) return
        val cookies = NetworkConfig.getInstance().cookieJar?.getCookiesFor(httpUrl).orEmpty()
        if (cookies.isEmpty()) return
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        for (cookie in cookies) {
            cookieManager.setCookie(url, cookie.toString())
        }
        cookieManager.flush()
    }

    /**
     * 让文章抓取只使用 WebView 对目标 host 已经持有的会话，不把 Wan API Cookie 带给第三方站点。
     */
    class WebViewCookieJar : CookieJar {
        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val rawCookieHeader = runCatching { CookieManager.getInstance().getCookie(url.toString()) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: return emptyList()
            return rawCookieHeader.split(';').mapNotNull { cookiePair ->
                Cookie.parse(url, cookiePair.trim())
            }
        }

        // 只读桥接：阅读抓取响应的 Set-Cookie 不回写至 WebView CookieManager，避免污染浏览会话。
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) = Unit
    }

    /**
     * WebView 主文档请求前的本地 Cookie 同步；不发起任何网络请求，始终返回 `null` 交由 WebView 正常加载。
     */
    class SyncInterceptor : WebRequestInterceptor {
        override fun intercept(request: WebResourceRequestInfo): android.webkit.WebResourceResponse? {
            if (request.isForMainFrame) syncToWebView(request.url.toString())
            return null
        }
    }
}
