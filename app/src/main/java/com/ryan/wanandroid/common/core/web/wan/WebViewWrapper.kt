package com.ryan.wanandroid.common.core.web.wan

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.text.TextUtils
import android.util.Log
import android.view.KeyEvent
import android.view.LayoutInflater
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.annotation.FloatRange
import androidx.core.net.toUri
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.ryan.wanandroid.common.core.web.core.WebViewCallbackManager
import com.ryan.wanandroid.common.core.web.core.model.HitResult
import com.ryan.wanandroid.common.core.web.core.plugin.WebViewPluginDispatcher
import com.ryan.wanandroid.common.core.web.core.view.PoolableWebView
import com.ryan.wanandroid.common.core.web.core.view.WebContainer
import com.ryan.wanandroid.common.core.web.wan.client.WanWebChromeClient
import com.ryan.wanandroid.common.core.web.wan.client.WanWebViewClient
import com.ryan.wanandroid.common.utils.CookieHelper
import com.ryan.wanandroid.common.utils.ResUtils
import com.ryan.wanandroid.common.utils.ThemeManager
import com.ryan.wanandroid.R
import me.zhanghai.android.materialprogressbar.MaterialProgressBar
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * WebView 包装管理类 — 业务页面与 WebView 之间的门面（Facade）。
 *
 * ## 职责
 * - **生命周期协调**：将 [PoolableWebView] 挂载到 [WebContainer]，管理 resume/pause/detach
 * - **Builder 配置**：暴露链式 setter 供 Activity/Fragment 注入回调和策略
 * - **导航操作**：提供 loadUrl/goBack/reload/goTop 等便捷方法
 * - **JS 工具**：提供 getShareInfo/scrollToKeywords 等页面内 JS 执行
 *
 * ## 不负责的事
 * - WebView 实例的创建/复用/销毁 → 由 [com.ryan.wanandroid.common.core.web.WebViewPool] 管理
 * - 资源拦截逻辑 → 由 [com.ryan.wanandroid.common.core.web.core.plugin.WebViewPluginDispatcher] 中的插件处理
 * - UI 组件（进度条、ChromeClient）→ 委托给独立的子组件
 *
 * ## 创建方式
 * 不要直接构造，通过 [com.ryan.wanandroid.common.core.web.WebViewPool.obtainHolder] 获取实例：
 * ```kotlin
 * val wrapper = WebViewPool.instance.obtainHolder(activity, webContainer)
 *     .setOnPageTitleCallback { title -> updateTitle(title) }
 *     .loadUrl("https://example.com")
 * ```
 */
class WebViewWrapper internal constructor(
    private val activity: Activity,
    private val webContainer: WebContainer,
    private val webView: PoolableWebView,
    progressBar: ProgressBar?
) {
    /** 底层 WebView 实例，供调用方执行 evaluateJavascript 等直接操作 */
    val underlyingWebView: WebView get() = webView

    /** 回调管理器 — 集中持有所有外部注入的回调实例 */
    private val callbacks = WebViewCallbackManager()

    /** 页面加载进度条（由调用方传入或自动膨胀 MaterialProgressBar） */
    private val loadingBar: ProgressBar

    // 状态与配置标识
    /** WebView 的 User-Agent 字符串，在 init 中从 WebSettings 获取后缓存 */
    val userAgent: String

    // ── 可通过 Builder 方法配置的行为开关 ──
    /** 是否允许通过 Intent 打开外部应用（非 http/https 协议的 URL） */
    private var allowOpenOtherApp = true
    /** 是否允许触发下载监听（拦截下载链接并尝试打开外部浏览器） */
    private var allowOpenDownload = true
    /** 是否允许非用户主动触发的页面重定向 */
    private var allowRedirect = true

    /** 图片长按回调（由调用方注入，避免 web 模块直接依赖 ImagePreviewDialog） */
    private var onImageLongClick: ((String) -> Unit)? = null
    /** URL 域名拦截策略（由调用方注入，避免 web 模块直接依赖 SettingUtils/HostInterceptUtils） */
    private var urlHostPolicy: (String?) -> Boolean = { false }

    // ── 内部运行状态 ──
    /** 加载进度条是否正在显示（由 WanWebChromeClient 更新） */
    private var isProgressShown = false
    /** 页面是否已滚动到底部（滚动离开后重置为 false） */
    private var isPageScrollEnd = false
    /** 当前正在加载的页面 URL（用于标题去重判断） */
    private var currentLink: String? = null
    /** 当前页面标题（用于标题去重判断） */
    private var currentTitle: String? = null

    init {
        activity.window.setFormat(PixelFormat.TRANSLUCENT)
        val color = ResUtils.getThemeColor(webContainer, R.attr.colorSurface)
        webContainer.setBackgroundColor(color)
        webContainer.addView(
            webView, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        loadingBar = progressBar ?: (LayoutInflater.from(activity).inflate(
            R.layout.basic_ui_progress_bar, webContainer, false
        ) as MaterialProgressBar).also {
            webContainer.addView(
                it, FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    activity.resources.getDimensionPixelSize(R.dimen.basic_ui_action_bar_loading_bar_height)
                )
            )
        }
        loadingBar.max = 100

        setupWebView()

        val webSetting = webView.settings
        userAgent = webSetting.userAgentString
        val isAppDarkMode = ThemeManager.isNightMode(activity)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(webSetting, isAppDarkMode)
        } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            @Suppress("DEPRECATION")
            WebSettingsCompat.setForceDark(
                webSetting,
                if (isAppDarkMode) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF
            )
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        // 使用提取后的独立 Client 类
        val chromeHost = object : WanWebChromeClient.Host {
            override var isProgressShown: Boolean
                get() = this@WebViewWrapper.isProgressShown
                set(value) { this@WebViewWrapper.isProgressShown = value }
            override var isPageScrollEnd: Boolean
                get() = this@WebViewWrapper.isPageScrollEnd
                set(value) { this@WebViewWrapper.isPageScrollEnd = value }
            override fun updateCurrentTitle(url: String, title: String): Boolean =
                this@WebViewWrapper.updateCurrentTitle(url, title)
        }
        webView.webChromeClient = WanWebChromeClient(activity, loadingBar, callbacks, chromeHost)

        val viewHost = object : WanWebViewClient.Host {
            override var currentLink: String?
                get() = this@WebViewWrapper.currentLink
                set(value) { this@WebViewWrapper.currentLink = value }
            override var currentTitle: String?
                get() = this@WebViewWrapper.currentTitle
                set(value) { this@WebViewWrapper.currentTitle = value }
            override var allowOpenOtherApp: Boolean
                get() = this@WebViewWrapper.allowOpenOtherApp
                set(value) { this@WebViewWrapper.allowOpenOtherApp = value }
            override var allowRedirect: Boolean
                get() = this@WebViewWrapper.allowRedirect
                set(value) { this@WebViewWrapper.allowRedirect = value }
            override fun updateCurrentTitle(url: String, title: String): Boolean =
                this@WebViewWrapper.updateCurrentTitle(url, title)
            override fun syncCookiesForWanAndroid(url: String?) =
                WebViewWrapper.syncCookiesForWanAndroid(url)
            override val pageUrl: String get() = this@WebViewWrapper.url
            override fun shouldInterceptByHostPolicy(host: String?): Boolean =
                this@WebViewWrapper.urlHostPolicy(host)
        }
        webView.webViewClient = WanWebViewClient(callbacks, viewHost)

        // 下载监听
        webView.setDownloadListener { url, _, _, _, _ ->
            if (!allowOpenDownload) return@setDownloadListener
            try {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    data = Uri.parse(url)
                }
                webView.context.startActivity(intent)
            } catch (_: Exception) {
            }
        }

        // 长按监听：图片预览（通过回调委托给调用方）
        webView.setOnLongClickListener {
            val hitTestResult = webView.hitTestResult
            val result = HitResult(hitTestResult)
            when (result.type) {
                HitResult.Type.IMAGE_TYPE, HitResult.Type.IMAGE_ANCHOR_TYPE, HitResult.Type.SRC_IMAGE_ANCHOR_TYPE -> {
                    onImageLongClick?.invoke(result.extra)
                    onImageLongClick != null
                }
                else -> false
            }
        }

        // 滚动监听
        webView.addOnScrollChangeListener(object : PoolableWebView.OnScrollChangeListener {
            override fun onScrollChange(
                webView: WebView, scrollX: Int, scrollY: Int, oldScrollX: Int, oldScrollY: Int
            ) {
                if (isProgressShown) return
                val percent = this@WebViewWrapper.percent
                callbacks.onPageScrollChangeListener?.onPageScrolled(percent)
                if (!isPageScrollEnd && percent >= 0.95f) {
                    Log.d(TAG, "onScrollChange: ")
                    isPageScrollEnd = true
                    callbacks.onPageScrollEndListener?.onPageScrollEnd()
                }
            }
        })
    }

    // ── 公开 API（保持不变） ──

    fun loadUrl(url: String): WebViewWrapper = apply { webView.loadUrl(url) }

    val url: String get() = webView.url ?: ""

    @get:FloatRange(from = 0.0, to = 1.0)
    val percent: Float
        get() {
            if (isProgressShown) return 0f
            val contentHeight = webView.contentHeight * webView.scale
            if (contentHeight <= 0f) return 0f
            return ((webView.scrollY + webView.height) / contentHeight).coerceIn(0f, 1f)
        }

    fun getShareInfo(callback: WebViewCallbackManager.OnShareInfoCallback?) {
        val js = """
            javascript:(function getShareInfo() {
                var map = {};
                map["title"] = document.title;
                var metaDesc = document.querySelector('meta[name="description"]');
                map["desc"] = metaDesc ? metaDesc.getAttribute('content') : "";
                var imgElements = document.getElementsByTagName("img");
                var imgs = [];
                for(var i = 0 ; i < imgElements.length; i++){
                    var imgEle = imgElements[i];
                    var w = imgEle.naturalWidth;
                    var h = imgEle.naturalHeight;
                    if(w > 200 && h > 100){
                        imgs.push(imgEle.src);
                    }
                }
                map["imgs"] = imgs;
                return map;
            })()
        """.trimIndent()
        webView.evaluateJavascript(js) { jsonString ->
            var title = ""
            var desc = ""
            val coverImages = mutableListOf<String>()
            try {
                val jsonObject = JSONObject(jsonString)
                title = jsonObject.optString("title")
                desc = jsonObject.optString("desc")
                val imageArray: JSONArray? = jsonObject.optJSONArray("imgs")
                if (imageArray != null) {
                    for (i in 0 until imageArray.length()) {
                        val img = imageArray.optString(i)
                        if (img.isNotEmpty() && !coverImages.contains(img)) coverImages.add(img)
                    }
                }
            } catch (e: JSONException) {
                e.printStackTrace()
            }
            if (title.isEmpty()) title = this.title
            if (desc.isEmpty()) desc = url
            callback?.onShareInfo(url, coverImages, title, desc)
        }
    }

    val title: String get() = webView.title ?: ""
    val hitTestResult: WebView.HitTestResult get() = webView.hitTestResult
    val canGoBack: Boolean get() = webView.canGoBack()
    val canGoForward: Boolean get() = webView.canGoForward()
    fun canGoBackOrForward(steps: Int): Boolean = webView.canGoBackOrForward(steps)
    fun goBack() { webView.goBack() }
    fun goForward() { webView.goForward() }
    fun goBackOrForward(steps: Int) { webView.goBackOrForward(steps) }
    fun reload() { webView.reload() }
    fun stopLoading() { webView.stopLoading() }

    fun goTop() {
        val js = """
            javascript:(function(){
                var timer = null;
                cancelAnimationFrame(timer);
                var startTime = +new Date();
                var b = document.body.scrollTop || document.documentElement.scrollTop;
                var d = 500;
                var c = b;
                var timer = requestAnimationFrame(function func(){
                    var t = d - Math.max(0, startTime - (+new Date()) + d);
                    document.documentElement.scrollTop = document.body.scrollTop = t * (-c) / d + b;
                    timer = requestAnimationFrame(func);
                    if(t == d){ cancelAnimationFrame(timer); }
                });
            })()
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun scrollToKeywords(keywordList: List<String>) {
        val keywords = TextUtils.join(",", keywordList)
        val js = """
            javascript:(function(){
                var keywords = '$keywords'.split(",");
                var pElements = document.getElementsByTagName('p');
                for(var i = 0; i < pElements.length; i++) {
                    var pEle = pElements[i];
                    var pText = pEle.innerHTML;
                    var match = true;
                    for (var j = 0; j < keywords.length; j++) {
                        if (pText.indexOf(keywords[j]) === -1) { match = false; break; }
                    }
                    if (match) { pEle.scrollIntoView(); break; }
                }
            })()
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun onResume() { webView.resumeTimers(); webView.onResume() }
    fun onPause() { webView.pauseTimers(); webView.onPause() }

    internal fun detach(): PoolableWebView {
        loadingBar.clearAnimation()
        return webView
    }

    fun handleKeyEvent(keyCode: Int, keyEvent: KeyEvent): Boolean {
        if (keyCode != KeyEvent.KEYCODE_BACK) return false
        if (webView.canGoBack()) { webView.goBack(); return true }
        return false
    }

    // ── Builder 风格配置方法（保持不变） ──

    fun setLoadCacheElseNetwork(loadCacheElseNetwork: Boolean): WebViewWrapper = apply {
        webView.settings.cacheMode =
            if (loadCacheElseNetwork) WebSettings.LOAD_CACHE_ELSE_NETWORK else WebSettings.LOAD_DEFAULT
    }
    fun setAllowOpenOtherApp(allowOpenOtherApp: Boolean): WebViewWrapper = apply { this.allowOpenOtherApp = allowOpenOtherApp }
    fun setAllowOpenDownload(allowOpenDownload: Boolean): WebViewWrapper = apply { this.allowOpenDownload = allowOpenDownload }
    fun setAllowRedirect(allowRedirect: Boolean): WebViewWrapper = apply { this.allowRedirect = allowRedirect }
    fun setUrlHostPolicy(policy: (String?) -> Boolean): WebViewWrapper = apply { this.urlHostPolicy = policy }
    fun setOnImageLongClick(handler: (String) -> Unit): WebViewWrapper = apply { this.onImageLongClick = handler }
    fun setOnPageTitleCallback(callback: WebViewCallbackManager.OnPageTitleCallback): WebViewWrapper = apply { callbacks.onPageTitleCallback = callback }
    fun setOnPageScrollChangeListener(listener: WebViewCallbackManager.OnPageScrollChangeListener): WebViewWrapper = apply { callbacks.onPageScrollChangeListener = listener }
    fun setOnPageScrollEndListener(listener: WebViewCallbackManager.OnPageScrollEndListener): WebViewWrapper = apply { callbacks.onPageScrollEndListener = listener }
    fun setOnPageLoadCallback(callback: WebViewCallbackManager.OnPageLoadCallback): WebViewWrapper = apply { callbacks.onPageLoadCallback = callback }
    fun setOnPageProgressCallback(callback: WebViewCallbackManager.OnPageProgressCallback): WebViewWrapper = apply { callbacks.onPageProgressCallback = callback }
    fun setOnHistoryUpdateCallback(callback: WebViewCallbackManager.OnHistoryUpdateCallback): WebViewWrapper = apply { callbacks.onHistoryUpdateCallback = callback }
    fun setOverrideUrlInterceptor(interceptor: WebViewCallbackManager.OverrideUrlInterceptor): WebViewWrapper = apply { callbacks.overrideUrlInterceptor = interceptor }
    fun setInterceptUrlInterceptor(interceptor: WebViewCallbackManager.InterceptUrlInterceptor): WebViewWrapper = apply { callbacks.interceptUrlInterceptor = interceptor }
    fun setPluginDispatcher(dispatcher: WebViewPluginDispatcher): WebViewWrapper = apply { callbacks.pluginDispatcher = dispatcher }

    private fun updateCurrentTitle(url: String, title: String): Boolean {
        if (TextUtils.equals(url, currentLink)) {
            if (!TextUtils.equals(title, currentTitle)) {
                currentTitle = title
                return true
            }
        }
        return false
    }

    // 回调接口已提取到 WebViewCallbackManager。
    // 调用方请直接使用 WebViewCallbackManager.OnPageTitleCallback 等类型。

    companion object {
        private val TAG = WebViewWrapper::class.java.simpleName

        /**
         * 创建 WebViewWrapper 实例的工厂方法。
         * 供 WebViewPool 调用。
         */
        @JvmStatic
        fun create(
            activity: Activity,
            container: WebContainer,
            webView: PoolableWebView,
            progressBar: ProgressBar?
        ): WebViewWrapper {
            return WebViewWrapper(activity, container, webView, progressBar)
        }

        /**
         * 为特定域名 (wanandroid) 同步本地 Cookie。
         * TODO: 阶段 4 将此逻辑从 devdroid 模块中剥离。
         */
        private fun syncCookiesForWanAndroid(url: String?) {
            if (url.isNullOrEmpty()) return
            val host = url.toUri().host
            if (host != "www.wanandroid.com") return
            val cookies = CookieHelper.getCookieForUrl(url)
            if (cookies.isEmpty()) return
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.removeSessionCookies(null)
            for (cookie in cookies) {
                cookieManager.setCookie(url, "${cookie.name}=${cookie.value}")
            }
            cookieManager.flush()
        }
    }
}
