package com.ryan.devdroid.common.core.web

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.net.Uri
import android.text.TextUtils
import android.util.Log
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.annotation.FloatRange
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.ryan.devdroid.common.core.web.view.PoolableWebView
import com.ryan.devdroid.common.core.web.view.WebContainer
import com.ryan.devdroid.common.utils.CookieHelper
import com.ryan.devdroid.common.utils.ResUtils
import com.ryan.devdroid.common.utils.ThemeManager
import com.ryan.wanandroid.R
import com.ryan.wanandroid.module.main.dialog.ImagePreviewDialog
import com.ryan.wanandroid.utils.SettingUtils
import me.zhanghai.android.materialprogressbar.MaterialProgressBar
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import per.goweii.anylayer.DecorLayer
import per.goweii.anylayer.ext.NullAnimatorCreator

/**
 * WebView 包装管理类
 * 负责 WebView 的初始化、生命周期管理、UI 进度条关联以及各种事件的回调拦截。
 *
 * 只负责"包装并操作一个已经准备好的 WebView"，不负责决定这个 WebView 从哪来、
 * 用完之后该销毁还是回收——这部分池化策略由 [WebViewPool] 负责。原来的设计是反过来的：
 * WebHolder 自己持有 WebViewPool 的引用，在构造/销毁时主动去问池子要 WebView、
 * 还 WebView，导致依赖方向搞反了（该不该复用是"池子"的职责，WebHolder 不需要
 * 也不应该认识 WebViewPool 的存在）。现在改为由 [WebViewPool.obtainHolder] 创建、
 * [WebViewPool.releaseHolder] 释放，WebHolder 本身对 WebViewPool 完全无感知。
 *
 * 因此不再暴露公开构造方法或 `with(...)` 工厂方法，只能通过 [WebViewPool.obtainHolder]
 * 拿到实例；生命周期结束时也不再自己调用 `onDestroy(destroyOrRecycle)`，而是调用
 * [WebViewPool.releaseHolder]。
 */
class WebViewWrapper private constructor(
    private val activity: Activity,
    private val webContainer: WebContainer,
    private val webView: PoolableWebView,
    progressBar: ProgressBar?
) {
    // 各种状态监听回调
    private var onPageScrollChangeListener: OnPageScrollChangeListener? = null
    private var onPageScrollEndListener: OnPageScrollEndListener? = null
    private var onPageTitleCallback: OnPageTitleCallback? = null
    private var onPageLoadCallback: OnPageLoadCallback? = null
    private var onPageProgressCallback: OnPageProgressCallback? = null
    private var onHistoryUpdateCallback: OnHistoryUpdateCallback? = null
    private var overrideUrlInterceptor: OverrideUrlInterceptor? = null
    private var interceptUrlInterceptor: InterceptUrlInterceptor? = null
    
    // 核心 UI 控件
    private val mProgressBar: ProgressBar
    
    // 状态与配置标识
    val userAgent: String
    private var allowOpenOtherApp = true
    private var allowOpenDownload = true
    private var allowRedirect = true
    private var isProgressShown = false
    private var isPageScrollEnd = false
    private var currentLink: String? = null
    private var currentTitle: String? = null
    
    init {
        // 设置窗口透明格式
        activity.window.setFormat(PixelFormat.TRANSLUCENT)
        
        // 设置背景色
        val color = ResUtils.getThemeColor(webContainer, R.attr.colorSurface)
        webContainer.setBackgroundColor(color)
        
        // 将 WebView 添加到容器中。webView 已经由 WebViewPool 创建/复用并完成基础配置，
        // 这里只负责把它挂进当前页面的容器里，不再关心它是新建的还是从池子里取出来的。
        webContainer.addView(
            webView, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        
        // 初始化进度条
        mProgressBar = progressBar ?: (LayoutInflater.from(activity).inflate(
            R.layout.basic_ui_progress_bar, webContainer, false
        ) as MaterialProgressBar).also {
            webContainer.addView(
                it, FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    activity.resources.getDimensionPixelSize(R.dimen.basic_ui_action_bar_loading_bar_height)
                )
            )
        }
        mProgressBar.max = 100
        
        setupWebView()
        
        // 获取并保存 UserAgent，处理深色模式
        val webSetting = webView.settings
        userAgent = webSetting.userAgentString
        // 获取当前 App 是否为深色模式
        val isAppDarkMode = ThemeManager.isNightMode(activity)
        
        // 1. 优先尝试使用最新的“算法变暗” (Algorithmic Darkening)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(webSetting, isAppDarkMode)
        } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            // 2. 降级兼容：如果不支持算法变暗，但支持老式的“强制变暗” (Force Dark)
            @Suppress("DEPRECATION") // 消除废弃警告，作为向下兼容的妥协方案
            WebSettingsCompat.setForceDark(
                webSetting,
                if (isAppDarkMode) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF
            )
        }
    }
    
    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.webChromeClient = WanWebChromeClient()
        webView.webViewClient = WanWebViewClient()
        
        // 下载监听：拦截并尝试调起外部浏览器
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
        
        // 长按监听：处理图片预览
        webView.setOnLongClickListener {
            val hitTestResult = webView.hitTestResult
            val result = HitResult(hitTestResult)
            
            when (result.type) {
                HitResult.Type.IMAGE_TYPE, HitResult.Type.IMAGE_ANCHOR_TYPE, HitResult.Type.SRC_IMAGE_ANCHOR_TYPE -> {
                    ImagePreviewDialog(activity, result.extra).show()
                    true
                }
                
                else -> false
            }
        }
        
        // 滚动监听：分发滚动进度，判断是否触底
        webView.addOnScrollChangeListener(object : PoolableWebView.OnScrollChangeListener {
            override fun onScrollChange(
                v: WebView, scrollX: Int, scrollY: Int, oldScrollX: Int, oldScrollY: Int
            ) {
                if (isProgressShown) return
                val percent = this@WebViewWrapper.percent
                onPageScrollChangeListener?.onPageScrolled(percent)
                
                if (!isPageScrollEnd && percent >= 0.95f) {
                    Log.d(TAG, "onScrollChange: ")
                    isPageScrollEnd = true
                    onPageScrollEndListener?.onPageScrollEnd()
                }
            }
        })
    }
    
    /**
     * 加载指定的 URL
     */
    fun loadUrl(url: String): WebViewWrapper = apply {
        webView.loadUrl(url)
    }
    
    /**
     * 获取当前 URL，为空时返回空字符串
     */
    val url: String
        get() = webView.url ?: ""
    
    /**
     * 获取页面当前的滚动百分比 (0.0 ~ 1.0)
     */
    @get:FloatRange(from = 0.0, to = 1.0)
    val percent: Float
        get() {
            if (isProgressShown) return 0f
            
            val contentHeight = webView.contentHeight * webView.scale
            if (contentHeight <= 0f) return 0f
            
            return ((webView.scrollY + webView.height) / contentHeight).coerceIn(0f, 1f)
        }
    
    /**
     * 执行 JS 抓取网页中的分享信息（标题、描述、首选图片列表）
     */
    fun getShareInfo(callback: OnShareInfoCallback?) {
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
        
        webView.evaluateJavascript(js) { s ->
            var title = ""
            var desc = ""
            val imgs = mutableListOf<String>()
            try {
                val jsonObject = JSONObject(s)
                title = jsonObject.optString("title")
                desc = jsonObject.optString("desc")
                val imgArr: JSONArray? = jsonObject.optJSONArray("imgs")
                if (imgArr != null) {
                    for (i in 0 until imgArr.length()) {
                        val img = imgArr.optString(i)
                        if (img.isNotEmpty() && !imgs.contains(img)) {
                            imgs.add(img)
                        }
                    }
                }
            } catch (e: JSONException) {
                e.printStackTrace()
            }
            if (title.isEmpty()) title = this.title
            if (desc.isEmpty()) desc = url
            
            callback?.onShareInfo(url, imgs, title, desc)
        }
    }
    
    val title: String
        get() = webView.title ?: ""
    
    val hitTestResult: WebView.HitTestResult
        get() = webView.hitTestResult
    val canGoBack: Boolean
        get() = webView.canGoBack()
    val canGoForward: Boolean
        get() = webView.canGoForward()
    
    fun canGoBackOrForward(steps: Int): Boolean = webView.canGoBackOrForward(steps)
    
    fun goBack() {
        webView.goBack()
    }
    
    fun goForward() {
        webView.goForward()
    }
    
    fun goBackOrForward(steps: Int) {
        webView.goBackOrForward(steps)
    }
    
    fun reload() {
        webView.reload()
    }
    
    fun stopLoading() {
        webView.stopLoading()
    }
    
    /**
     * 执行 JS 让网页滚动到顶部（带有平滑动画）
     */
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
                    if(t == d){
                        cancelAnimationFrame(timer);
                    }
                });
            })()
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }
    
    /**
     * 滚动到页面中匹配指定关键字的段落
     */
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
                        if (pText.indexOf(keywords[j]) === -1) {
                            match = false;
                            break;
                        }
                    }
                    if (match) {
                        pEle.scrollIntoView();
                        break;
                    }
                }
            })()
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }
    
    fun onResume() {
        webView.resumeTimers()
        webView.onResume()
    }
    
    fun onPause() {
        webView.pauseTimers()
        webView.onPause()
    }
    
    /**
     * 完成 WebHolder 自身份内的清理（进度条动画、解绑等），并交出内部持有的 WebView。
     *
     * 只负责"自己该收尾的部分"，不再决定这个 WebView 接下来是被销毁还是放回池子——
     * 那是 [WebViewPool.releaseHolder] 的职责，调用方应该用它替代原来的
     * `onDestroy(destroyOrRecycle)`，而不是直接调用这个方法。
     *
     * 标记为 internal：只允许同 module 内的 [WebViewPool] 调用，避免业务代码
     * 绕过 [WebViewPool.releaseHolder] 直接拿到 WebView 却不做后续 destroy/recycle 处理。
     */
    internal fun detach(): PoolableWebView {
        mProgressBar.clearAnimation()
        return webView
    }
    
    /**
     * 处理返回按键
     */
    fun handleKeyEvent(keyCode: Int, keyEvent: KeyEvent): Boolean {
        if (keyCode != KeyEvent.KEYCODE_BACK) return false
        if (webView.canGoBack()) {
            webView.goBack()
            return true
        }
        return false
    }
    
    // Builder 风格的配置方法集（使用 apply 返回自身）
    
    fun setLoadCacheElseNetwork(loadCacheElseNetwork: Boolean): WebViewWrapper = apply {
        webView.settings.cacheMode =
            if (loadCacheElseNetwork) WebSettings.LOAD_CACHE_ELSE_NETWORK else WebSettings.LOAD_DEFAULT
    }
    
    fun setAllowOpenOtherApp(allowOpenOtherApp: Boolean): WebViewWrapper = apply {
        this.allowOpenOtherApp = allowOpenOtherApp
    }
    
    fun setAllowOpenDownload(allowOpenDownload: Boolean): WebViewWrapper = apply {
        this.allowOpenDownload = allowOpenDownload
    }
    
    fun setAllowRedirect(allowRedirect: Boolean): WebViewWrapper = apply {
        this.allowRedirect = allowRedirect
    }
    
    fun setOnPageTitleCallback(callback: OnPageTitleCallback): WebViewWrapper = apply {
        this.onPageTitleCallback = callback
    }
    
    fun setOnPageScrollChangeListener(listener: OnPageScrollChangeListener): WebViewWrapper = apply {
        this.onPageScrollChangeListener = listener
    }
    
    fun setOnPageScrollEndListener(listener: OnPageScrollEndListener): WebViewWrapper = apply {
        this.onPageScrollEndListener = listener
    }
    
    fun setOnPageLoadCallback(callback: OnPageLoadCallback): WebViewWrapper = apply {
        this.onPageLoadCallback = callback
    }
    
    fun setOnPageProgressCallback(callback: OnPageProgressCallback): WebViewWrapper = apply {
        this.onPageProgressCallback = callback
    }
    
    fun setOnHistoryUpdateCallback(callback: OnHistoryUpdateCallback): WebViewWrapper = apply {
        this.onHistoryUpdateCallback = callback
    }
    
    fun setOverrideUrlInterceptor(interceptor: OverrideUrlInterceptor): WebViewWrapper = apply {
        this.overrideUrlInterceptor = interceptor
    }
    
    fun setInterceptUrlInterceptor(interceptor: InterceptUrlInterceptor): WebViewWrapper = apply {
        this.interceptUrlInterceptor = interceptor
    }
    
    private fun updateCurrentTitle(url: String, title: String): Boolean {
        if (TextUtils.equals(url, currentLink)) {
            if (!TextUtils.equals(title, currentTitle)) {
                currentTitle = title
                return true
            }
        }
        return false
    }
    
    /**
     * WebChromeClient 的具体实现：处理标题、进度条及全屏自定义 View 播放等。
     */
    inner class WanWebChromeClient : WebChromeClient() {
        private var customViewLayer: DecorLayer? = null
        private var customViewCallback: CustomViewCallback? = null
        private var oldActivityOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        
        override fun onReceivedTitle(view: WebView, title: String) {
            super.onReceivedTitle(view, title)
            if (view.url?.let { updateCurrentTitle(it, title) } == true) {
                onPageTitleCallback?.onReceivedTitle(title)
            }
        }
        
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            super.onProgressChanged(view, newProgress)
            isPageScrollEnd = false
            
            if (newProgress < 30) {
                if (!isProgressShown) {
                    isProgressShown = true
                    onShowProgress()
                }
                triggerProgressChanged(newProgress)
            } else if (newProgress > 80) {
                triggerProgressChanged(newProgress)
                if (isProgressShown) {
                    isProgressShown = false
                    onHideProgress()
                }
            } else {
                triggerProgressChanged(newProgress)
            }
        }
        
        private fun onShowProgress() {
            showProgressUI()
            onPageProgressCallback?.onShowProgress()
        }
        
        private fun triggerProgressChanged(progress: Int) {
            setProgressUI(progress)
            onPageProgressCallback?.onProgressChanged(progress)
        }
        
        private fun onHideProgress() {
            hideProgressUI()
            onPageProgressCallback?.onHideProgress()
        }
        
        private fun setProgressUI(progress: Int) {
            mProgressBar.setProgress(progress, true)
        }
        
        // 使用 AnimatorListenerAdapter 替代全量实现
        private fun showProgressUI() {
            mProgressBar.animate().alpha(1f).setDuration(200)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationStart(animation: Animator) {
                        mProgressBar.visibility = View.VISIBLE
                        setProgressUI(0)
                    }
                }).start()
        }
        
        private fun hideProgressUI() {
            mProgressBar.animate().alpha(0f).setDuration(200)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        setProgressUI(100)
                        mProgressBar.visibility = View.GONE
                    }
                }).start()
        }
        
        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            customViewLayer?.dismiss()
            customViewCallback?.onCustomViewHidden()
            
            customViewCallback = callback
            customViewLayer = DecorLayer(activity).apply {
                setLevel(Int.MAX_VALUE)
                setAnimator(NullAnimatorCreator())
                view.layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                )
                child = view
                show()
            }
            
            oldActivityOrientation = activity.requestedOrientation
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            val insetsController =
                WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
            
        }
        
        override fun onHideCustomView() {
            customViewLayer?.dismiss()
            customViewLayer = null
            
            customViewCallback?.onCustomViewHidden()
            customViewCallback = null
            
            activity.requestedOrientation = oldActivityOrientation
            val insetsController =
                WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    
    /**
     * WebViewClient 的具体实现：负责资源拦截、页面路由跳转控制。
     */
    inner class WanWebViewClient : WebViewClient() {
        private fun shouldInterceptRequest(
            reqUri: Uri, reqHeaders: Map<String, String>?, reqMethod: String?
        ): WebResourceResponse? {
            val urlString = reqUri.toString()
            syncCookiesForWanAndroid(urlString)
            return interceptUrlInterceptor?.onInterceptUrl(reqUri, reqHeaders, reqMethod)
        }
        
        private fun shouldOverrideUrlLoading(view: WebView, uri: Uri): Boolean {
            val originalUrl = view.originalUrl
            val hit = view.hitTestResult
            
            // 处理非用户点击触发的重定向
            if (hit.type == WebView.HitTestResult.UNKNOWN_TYPE || TextUtils.isEmpty(hit.extra)) {
                if (!allowRedirect) {
                    if (!TextUtils.isEmpty(originalUrl) && (originalUrl!!.startsWith("http://") || originalUrl.startsWith(
                            "https://"
                        ))
                    ) {
                        return true
                    }
                }
            }
            
            val scheme = uri.scheme
            // 对于非 http/https 协议，尝试唤起外部应用
            if (scheme != "http" && scheme != "https") {
                if (allowOpenOtherApp) {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, uri)
                        view.context.startActivity(intent)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                return true
            }
            
            // 外部拦截器逻辑
            if (overrideUrlInterceptor?.onOverrideUrl(uri.toString()) == true) {
                return true
            }
            
            // 根据设置的白名单/黑名单模式拦截 URL
            return when (SettingUtils.getInstance().urlInterceptType) {
                HostInterceptUtils.TYPE_ONLY_WHITE -> !HostInterceptUtils.isWhiteHost(uri.host)
                HostInterceptUtils.TYPE_INTERCEPT_BLACK -> HostInterceptUtils.isBlackHost(uri.host)
                else -> false
            }
        }
        
        @Deprecated("Deprecated in Java")
        override fun shouldInterceptRequest(view: WebView, url: String): WebResourceResponse? {
            return shouldInterceptRequest(url.toUri(), null, null)
        }
        
        override fun shouldInterceptRequest(
            view: WebView, request: WebResourceRequest
        ): WebResourceResponse? {
            return shouldInterceptRequest(request.url, request.requestHeaders, request.method)
        }
        
        @Deprecated("Deprecated in Java")
        override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
            return shouldOverrideUrlLoading(view, url.toUri())
        }
        
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            return shouldOverrideUrlLoading(view, request.url)
        }
        
        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            currentLink = url
            currentTitle = null
            if (updateCurrentTitle(url, url)) {
                onPageTitleCallback?.onReceivedTitle(this@WebViewWrapper.url)
            }
            onPageLoadCallback?.onPageStarted()
        }
        
        override fun onPageFinished(view: WebView, url: String) {
            super.onPageFinished(view, url)
            if (updateCurrentTitle(url, title)) {
                onPageTitleCallback?.onReceivedTitle(title)
            }
            onPageLoadCallback?.onPageFinished()
        }
        
        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            super.doUpdateVisitedHistory(view, url, isReload)
            onHistoryUpdateCallback?.onHistoryUpdate(isReload)
        }
    }
    
    // 回调接口定义
    
    fun interface OnShareInfoCallback {
        fun onShareInfo(url: String, covers: List<String>, title: String, desc: String)
    }
    
    fun interface OnPageScrollChangeListener {
        fun onPageScrolled(@FloatRange(from = 0.0, to = 1.0) percent: Float)
    }
    
    fun interface OnPageScrollEndListener {
        fun onPageScrollEnd()
    }
    
    fun interface OnLongClickHitTestResult {
        fun onHitTestResult(result: HitResult): Boolean
    }
    
    fun interface OnPageTitleCallback {
        fun onReceivedTitle(title: String)
    }
    
    interface OnPageLoadCallback {
        fun onPageStarted()
        fun onPageFinished()
    }
    
    interface OnPageProgressCallback {
        fun onShowProgress()
        fun onProgressChanged(progress: Int)
        fun onHideProgress()
    }
    
    fun interface OnHistoryUpdateCallback {
        fun onHistoryUpdate(isReload: Boolean)
    }
    
    fun interface OverrideUrlInterceptor {
        fun onOverrideUrl(url: String): Boolean
    }
    
    fun interface InterceptUrlInterceptor {
        fun onInterceptUrl(
            reqUri: Uri, reqHeaders: Map<String, String>?, reqMethod: String?
        ): WebResourceResponse?
    }
    
    companion object {
        private val TAG = WebViewWrapper::class.java.simpleName
        
        /**
         * 由 [WebViewPool.obtainHolder] 调用的内部工厂方法。
         *
         * 标记为 internal + 构造函数 private：外部业务代码不能直接 `WebHolder(...)`
         * 也不能拿到一个裸的构造入口，只能通过 [WebViewPool.obtainHolder] 获取实例——
         * 这样才能保证每个 WebHolder 背后的 WebView 都是经由 WebViewPool 统一分配的，
         * 不会出现"业务代码自己 new 一个 WebView 传进来，却不受池化管理"的情况。
         */
        internal fun create(
            activity: Activity,
            container: WebContainer,
            webView: PoolableWebView,
            progressBar: ProgressBar?
        ): WebViewWrapper {
            return WebViewWrapper(activity, container, webView, progressBar)
        }
        
        /**
         * 为特定域名 (wanandroid) 同步本地 Cookie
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