package per.goweii.wanandroid.core.web.policy

import android.webkit.CookieManager
import com.crayon.web.browser.WebRequestInterceptor
import com.crayon.web.browser.WebResourceRequestInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import per.goweii.wanandroid.core.network.NetworkConfig

/**
 * WanAndroid 登录状态在 OkHttp CookieJar 与系统 WebView CookieManager 之间的边界。
 */
object WanCookieBridge {
    private const val WAN_HOST = "www.wanandroid.com"
    
    /**
     * Cookie 持久化不能占用 WebView 的 shouldInterceptRequest 线程：`CookieManager.flush()` 会阻塞并做磁盘 I/O。
     * 这里用 conflated channel 合并连续请求，在独立 IO 线程串行执行。
     */
    private val flushRequests = Channel<Unit>(Channel.CONFLATED)
    private val flushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    init {
        flushScope.launch {
            for (ignored in flushRequests) {
                try {
                    CookieManager.getInstance().flush()
                } catch (_: Exception) {
                    // 持久化失败不影响当前 Cookie 内存态的即时生效。
                }
            }
        }
    }
    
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
        flushRequests.trySend(Unit)
    }
    
    /**
     * 仅清理 App 管理的 WanAndroid 主站 WebView Cookie，避免影响用户在第三方站点的浏览会话。
     */
    fun clearWanCookies() {
        try {
            val cookieManager = CookieManager.getInstance()
            for (origin in WAN_COOKIE_ORIGINS) {
                val raw = cookieManager.getCookie(origin).orEmpty()
                if (raw.isBlank()) continue
                raw.split(';').forEach { pair ->
                    val name = pair.substringBefore('=').trim()
                    if (name.isNotEmpty()) {
                        cookieManager.setCookie(origin, "$name=; Max-Age=0; Path=/")
                        cookieManager.setCookie(
                            origin,
                            "$name=; Max-Age=0; Path=/; Domain=.wanandroid.com"
                        )
                    }
                }
            }
            flushRequests.trySend(Unit)
        } catch (_: Exception) {
            // 清理失败不阻断登出流程。
        }
    }
    
    private val WAN_COOKIE_ORIGINS = listOf(
        "https://www.wanandroid.com",
        "https://wanandroid.com",
    )
    
    /**
     * 让文章抓取只使用 WebView 对目标 host 已经持有的会话，不把 Wan API Cookie 带给第三方站点。
     */
    class WebViewCookieJar : CookieJar {
        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val rawCookieHeader =
                runCatching { CookieManager.getInstance().getCookie(url.toString()) }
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
