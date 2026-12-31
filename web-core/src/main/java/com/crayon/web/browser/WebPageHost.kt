package com.crayon.web.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.net.http.SslError
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Parcel
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.annotation.RequiresApi
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.crayon.web.theme.WebThemeSource
import com.crayon.web.util.ContentUtils
import androidx.core.net.toUri

/**
 * 单个页面会话拥有的唯一可见 WebView 宿主。
 *
 * 负责安全默认配置、主题应用、导航策略、页面生命周期、全屏视频与渲染进程崩溃自动重建；
 * 不包含任何业务站点规则、网络抓取或阅读解析逻辑。
 */
class WebPageHost(
    private val activity: Activity,
    private val container: ViewGroup,
    private val config: WebViewConfig,
    private val themeSource: WebThemeSource,
    var navigationPolicy: WebNavigationPolicy = WebNavigationPolicy.HTTP_ONLY,
    private val requestInterceptors: List<WebRequestInterceptor> = emptyList(),
    private val assetHost: WebAssetHost? = null,
    private val pageLifecycle: WebPageLifecycle? = null,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    /** 当前挂载的 WebView；在 [release] 后或渲染进程崩溃重建间隙为 `null`。 */
    var webView: WebView? = null
        private set

    /** 当前宿主运行状态。 */
    var hostState: WebHostState = WebHostState.READY
        private set

    private var isReleased = false
    private var observedOwner: LifecycleOwner? = null
    private var lifecycleObserver: DefaultLifecycleObserver? = null
    private var lastLoad: WebPageLoad? = null
    private var loadGeneration: Long = 0L
    private var consecutiveRendererRecoveryCount: Int = 0
    private var pendingRecoveryNotification: Boolean = false

    private var fullscreenContainer: FrameLayout? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var previousBarBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
    private var previouslyVisibleBars = 0
    private var previousOrientation: Int = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

    init {
        createWebView()
    }

    /** 将 WebView 的 resume / pause / release 绑定到 [owner] 生命周期；重复调用会替换旧观察者。 */
    fun attachTo(owner: LifecycleOwner) {
        if (isReleased) return
        detachLifecycleObserver()
        val observer = object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                resume()
            }

            override fun onPause(owner: LifecycleOwner) {
                pause()
            }

            override fun onDestroy(owner: LifecycleOwner) {
                release()
            }
        }
        owner.lifecycle.addObserver(observer)
        observedOwner = owner
        lifecycleObserver = observer
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            resume()
        }
    }

    /** 加载远程 URL（统一经过 [navigationPolicy] 校验），并记录用于渲染进程异常退出后的自动恢复。 */
    fun loadUrl(url: String, hasGesture: Boolean = true): WebPageHost {
        if (isReleased) return this
        val decision = evaluateNavigation(
            WebNavigationRequest(
                url = url,
                isForMainFrame = true,
                isRedirect = false,
                hasGesture = hasGesture,
            ),
        )
        when (decision) {
            WebNavigationDecision.ALLOW -> {
                ensureWebViewReadyForManualLoad()
                loadGeneration++
                lastLoad = WebPageLoad.Url(url)
                webView?.loadUrl(url)
            }

            WebNavigationDecision.OPEN_EXTERNAL -> {
                openExternally(url.toUri())
            }

            WebNavigationDecision.BLOCK -> {
                pageLifecycle?.onNavigationBlocked(url)
            }

            WebNavigationDecision.HANDLED -> Unit
        }
        return this
    }

    /** 只保存已提交的当前文档，避免加载中重建时把上一页的历史套到新地址。 */
    fun saveHistory(currentUrl: String): Bundle? {
        val view = webView ?: return null
        if (currentUrl.isBlank()) return null
        val state = Bundle()
        val history = runCatching { view.saveState(state) }.getOrNull() ?: return null
        if (history.size == 0 || history.currentItem?.url != currentUrl) return null
        // 避免过大的浏览记录占满 Activity 保存状态的 Binder 事务，超限时由宿主按 URL 恢复。
        val parcel = Parcel.obtain()
        return try {
            parcel.writeBundle(state)
            state.takeIf { parcel.dataSize() <= MAX_SAVED_HISTORY_BYTES }
        } finally {
            parcel.recycle()
        }
    }

    /** 在首次 loadUrl 之前恢复历史，保留当前策略校验和渲染进程重建所需的恢复点。 */
    fun restoreHistory(state: Bundle, currentUrl: String): Boolean {
        val view = webView ?: return false
        if (lastLoad != null || currentUrl.isBlank()) return false
        val decision = evaluateNavigation(WebNavigationRequest(currentUrl))
        if (decision != WebNavigationDecision.ALLOW) return false
        val history = runCatching { view.restoreState(state) }.getOrNull() ?: return false
        if (history.size == 0 || history.currentItem?.url != currentUrl) return false
        loadGeneration++
        lastLoad = WebPageLoad.Url(currentUrl)
        pageLifecycle?.onHistoryChanged(view.canGoBack(), view.canGoForward())
        return true
    }

    /** 以指定安全来源 [baseUrl] 加载本地生成的 HTML 字符串，并记录用于崩溃重建恢复。 */
    fun loadHtml(html: String, baseUrl: String): WebPageHost {
        if (isReleased) return this
        ensureWebViewReadyForManualLoad()
        loadGeneration++
        lastLoad = WebPageLoad.Html(html, baseUrl)
        webView?.loadDataWithBaseURL(baseUrl, html, "text/html", "utf-8", null)
        return this
    }

    /** 刷新当前页面；若此前因连续崩溃耗尽自动恢复次数，主动刷新会重建 WebView 并重新加载最近内容。 */
    fun reload(): WebPageHost {
        if (isReleased) return this
        val existing = webView
        if (existing != null) {
            existing.reload()
            return this
        }
        if (hostState == WebHostState.FAILED || hostState == WebHostState.RECOVERING) {
            val target = lastLoad
            ensureWebViewReadyForManualLoad()
            when (target) {
                is WebPageLoad.Url -> loadUrl(target.url)
                is WebPageLoad.Html -> loadHtml(target.html, target.baseUrl)
                null -> Unit
            }
        }
        return this
    }

    /** 尝试回退 WebView 历史记录，无法回退时返回 `false`。 */
    fun goBack(): Boolean {
        val view = webView ?: return false
        if (!view.canGoBack()) return false
        view.goBack()
        return true
    }

    /** 尝试前进 WebView 历史记录，无法前进时返回 `false`。 */
    fun goForward(): Boolean {
        val view = webView ?: return false
        if (!view.canGoForward()) return false
        view.goForward()
        return true
    }

    fun stopLoading() {
        webView?.stopLoading()
    }

    /** 优先退出视频全屏，其次回退网页历史；均未消费时返回 `false` 交由宿主关闭页面。 */
    fun handleBackPressed(): Boolean = exitFullscreen() || goBack()

    /**
     * 同步当前页面主题到容器背景与 WebView 深色策略。
     *
     * 阅读模式关闭算法暗黑化以避免破坏自研 Material 3 CSS 对比度；原网页模式按主题开关委托内核处理。
     */
    fun applyTheme() {
        if (isReleased) return
        val theme = themeSource.resolve(activity)
        val view = webView ?: return
        container.setBackgroundColor(theme.colors.surface)
        view.setBackgroundColor(theme.colors.surface)
        val settings = view.settings
        val darken = config.profile != WebPageProfile.READER && theme.isDark
        // API 33+ 由系统提供此接口，WebView APK 可能没有对应的 AndroidX 扩展。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            settings.isAlgorithmicDarkeningAllowed = darken
        } else if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, darken)
        } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            @Suppress("DEPRECATION")
            WebSettingsCompat.setForceDark(
                settings,
                if (darken) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF,
            )
        }
    }

    fun refreshTheme() = applyTheme()

    fun resume() {
        webView?.onResume()
    }

    fun pause() {
        // 不调用 pauseTimers()：它是进程级全局开关，会冻结其他存活页面中的 WebView 定时器。
        webView?.onPause()
    }

    /** 幂等释放 WebView、全屏覆盖层、延迟重建任务与生命周期监听。 */
    fun release() {
        if (isReleased) return
        isReleased = true
        hostState = WebHostState.RELEASED
        pendingRecoveryNotification = false
        loadGeneration++
        detachLifecycleObserver()
        mainHandler.removeCallbacksAndMessages(null)
        exitFullscreen()
        val view = webView
        webView = null
        if (view != null) {
            pageLifecycle?.onWebViewReleasing(view)
            try {
                view.stopLoading()
            } catch (_: Exception) {
                // 渲染进程已退出时 stopLoading 可能抛异常，销毁流程必须继续。
            }
            view.setDownloadListener(null)
            (view.parent as? ViewGroup)?.removeView(view)
            try {
                view.destroy()
            } catch (_: Exception) {
                // 销毁异常不能阻断宿主释放。
            }
        }
        fullscreenCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView() {
        val view = WebView(activity)
        view.overScrollMode = View.OVER_SCROLL_NEVER
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        view.settings.apply {
            javaScriptEnabled = config.javaScriptEnabled
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            domStorageEnabled = config.domStorageEnabled
            allowFileAccess = config.fileAccessEnabled
            allowContentAccess = config.contentAccessEnabled
            mixedContentMode = config.mixedContentMode
            setSupportZoom(config.supportZoom)
            builtInZoomControls = false
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            // 阅读模式禁用 TEXT_AUTOSIZING，避免 WebView 二次放大自研 CSS 设定的字号。
            layoutAlgorithm = if (config.profile == WebPageProfile.READER) {
                WebSettings.LayoutAlgorithm.NORMAL
            } else {
                WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
            }
            setGeolocationEnabled(false)
            cacheMode = config.cacheMode
            mediaPlaybackRequiresUserGesture = config.mediaPlaybackRequiresUserGesture
            blockNetworkLoads = config.blockNetworkLoads
            config.userAgent?.takeIf { it.isNotBlank() }?.let { userAgentString = it }
        }
        CookieManager.getInstance()
            .setAcceptThirdPartyCookies(view, config.thirdPartyCookiesEnabled)

        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean = view !== webView || interceptNavigation(request)

            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest,
            ): WebResourceResponse? = interceptRequest(request)

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                // 旧实例销毁后仍可能回调，不能再更新重建后的页面状态。
                if (view !== webView) return
                super.onPageStarted(view, url, favicon)
                // 仅在 URL 模式下跟随跳转更新恢复点，避免覆盖本地阅读 HTML 快照。
                if (lastLoad is WebPageLoad.Url && ContentUtils.isHttpOrHttps(url)) {
                    lastLoad = WebPageLoad.Url(url)
                }
                pageLifecycle?.onPageStarted(url)
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (view !== webView) return
                super.onPageFinished(view, url)
                consecutiveRendererRecoveryCount = 0
                hostState = WebHostState.READY
                val notifyRecovered = pendingRecoveryNotification
                pendingRecoveryNotification = false
                pageLifecycle?.onPageFinished(url)
                if (view !== webView) return
                pageLifecycle?.onHistoryChanged(view.canGoBack(), view.canGoForward())
                if (notifyRecovered) {
                    pageLifecycle?.onRendererRecovered()
                }
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                if (view !== webView) return
                super.doUpdateVisitedHistory(view, url, isReload)
                pageLifecycle?.onHistoryChanged(view.canGoBack(), view.canGoForward())
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (view !== webView) return
                super.onReceivedError(view, request, error)
                if (request.isForMainFrame) {
                    pageLifecycle?.onPageError(
                        error.errorCode,
                        error.description?.toString().orEmpty(),
                        request.url.toString(),
                    )
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse,
            ) {
                if (view !== webView) return
                super.onReceivedHttpError(view, request, errorResponse)
                if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                    pageLifecycle?.onHttpError(
                        errorResponse.statusCode,
                        errorResponse.reasonPhrase.orEmpty(),
                        request.url.toString(),
                    )
                }
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                // 永不提供 proceed 旁路；无论主文档还是子资源，证书错误都先安全取消。
                handler.cancel()
                if (view !== webView) return
                // onReceivedSslError 也会被子资源（图片/脚本/iframe）的证书错误触发，且没有 request.isForMainFrame。
                // 只有错误 URL 就是当前主文档时才转成整页错误，否则仅取消该子资源。
                if (isCurrentMainDocumentUrl(error.url)) {
                    pageLifecycle?.onPageError(
                        WebViewClient.ERROR_FAILED_SSL_HANDSHAKE,
                        "SSL 证书校验失败：${sslErrorDescription(error.primaryError)}",
                        error.url?.takeIf { it.isNotBlank() } ?: view.url.orEmpty(),
                    )
                }
            }

            @RequiresApi(Build.VERSION_CODES.O)
            override fun onRenderProcessGone(
                view: WebView,
                detail: RenderProcessGoneDetail,
            ): Boolean {
                if (view !== webView) return true
                exitFullscreen()
                pageLifecycle?.onWebViewReleasing(view)
                (view.parent as? ViewGroup)?.removeView(view)
                view.setDownloadListener(null)
                try {
                    view.destroy()
                } catch (_: Exception) {
                    // 渲染进程已异常退出，销毁失败时仍允许宿主重建新实例。
                }
                webView = null
                consecutiveRendererRecoveryCount++
                pageLifecycle?.onRenderProcessGone(detail.didCrash())
                if (consecutiveRendererRecoveryCount <= MAX_RENDERER_RECOVERY_ATTEMPTS) {
                    hostState = WebHostState.RECOVERING
                    pendingRecoveryNotification = true
                    recreateAfterRendererGone()
                } else {
                    hostState = WebHostState.FAILED
                    pendingRecoveryNotification = false
                    val failedUrl = (lastLoad as? WebPageLoad.Url)?.url.orEmpty()
                    pageLifecycle?.onPageError(
                        ERROR_RENDERER_RECOVERY_EXHAUSTED,
                        "网页渲染进程连续异常退出，点击刷新可重新加载",
                        failedUrl,
                    )
                }
                // 返回 true 表明已接管崩溃恢复，阻止系统直接杀掉宿主进程。
                return true
            }
        }

        view.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (view !== webView) return
                super.onProgressChanged(view, newProgress)
                pageLifecycle?.onProgressChanged(newProgress)
            }

            override fun onReceivedTitle(view: WebView, title: String) {
                if (view !== webView) return
                super.onReceivedTitle(view, title)
                pageLifecycle?.onTitleChanged(title)
            }

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                enterFullscreen(view, callback)
            }

            override fun onHideCustomView() {
                exitFullscreen()
            }
        }

        view.setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
            pageLifecycle?.onDownloadRequested(
                WebDownloadRequest(url, userAgent, contentDisposition, mimeType, contentLength),
            )
        }

        val layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        container.addView(view, layoutParams)
        webView = view
        applyTheme()
        pageLifecycle?.onWebViewReady(view)
    }

    private fun evaluateNavigation(request: WebNavigationRequest): WebNavigationDecision =
        runCatching { navigationPolicy.onNavigation(request) }.getOrDefault(WebNavigationDecision.BLOCK)

    private fun interceptNavigation(request: WebResourceRequest): Boolean {
        val url = request.url.toString()
        val decision = evaluateNavigation(
            WebNavigationRequest(
                url = url,
                isForMainFrame = request.isForMainFrame,
                isRedirect = request.isRedirect,
                hasGesture = request.hasGesture(),
            ),
        )
        return when (decision) {
            WebNavigationDecision.ALLOW -> false
            WebNavigationDecision.BLOCK -> {
                if (request.isForMainFrame) {
                    pageLifecycle?.onNavigationBlocked(url)
                }
                true
            }

            WebNavigationDecision.OPEN_EXTERNAL -> {
                openExternally(request.url)
                true
            }

            WebNavigationDecision.HANDLED -> true
        }
    }

    private fun interceptRequest(request: WebResourceRequest): WebResourceResponse? {
        val uri = request.url
        // 本地安全资源优先于外部拦截器，避免业务规则误拦阅读运行时脚本/字体。
        assetHost?.shouldInterceptRequest(uri)?.let { return it }
        val requestInfo = WebResourceRequestInfo(
            url = uri,
            method = request.method.orEmpty(),
            requestHeaders = request.requestHeaders.orEmpty(),
            isForMainFrame = request.isForMainFrame,
        )
        for (interceptor in requestInterceptors) {
            val response = runCatching { interceptor.intercept(requestInfo) }.getOrNull()
            if (response != null) return response
        }
        return null
    }

    private fun openExternally(uri: Uri) {
        try {
            activity.startActivity(
                Intent(Intent.ACTION_VIEW, uri).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                },
            )
        } catch (_: Exception) {
            // 无可用外部应用处理该 scheme 时静默停留当前页，避免异常逃逸到 WebView 回调。
        }
    }

    private fun ensureWebViewReadyForManualLoad() {
        if (webView != null || isReleased || activity.isFinishing || activity.isDestroyed) return
        mainHandler.removeCallbacksAndMessages(null)
        consecutiveRendererRecoveryCount = 0
        pendingRecoveryNotification = false
        createWebView()
        hostState = WebHostState.READY
    }

    private fun recreateAfterRendererGone() {
        val scheduledGeneration = loadGeneration
        val snapshotLoad = lastLoad
        mainHandler.post {
            if (isReleased || activity.isFinishing || activity.isDestroyed) return@post
            if (webView == null) {
                createWebView()
            }
            hostState = WebHostState.READY
            // 若在异步重建期间宿主发起了新的加载，以最新的 lastLoad 为准，避免旧恢复任务覆盖新页面。
            val targetLoad = if (loadGeneration == scheduledGeneration) snapshotLoad else lastLoad
            when (targetLoad) {
                is WebPageLoad.Url -> {
                    val decision = evaluateNavigation(
                        WebNavigationRequest(
                            url = targetLoad.url,
                            isForMainFrame = true,
                            isRedirect = false,
                            hasGesture = false,
                        ),
                    )
                    when (decision) {
                        WebNavigationDecision.ALLOW -> webView?.loadUrl(targetLoad.url)
                        WebNavigationDecision.BLOCK -> {
                            pendingRecoveryNotification = false
                            pageLifecycle?.onNavigationBlocked(targetLoad.url)
                        }

                        WebNavigationDecision.OPEN_EXTERNAL -> {
                            pendingRecoveryNotification = false
                            openExternally(targetLoad.url.toUri())
                        }

                        WebNavigationDecision.HANDLED -> {
                            pendingRecoveryNotification = false
                        }
                    }
                }

                is WebPageLoad.Html -> webView?.loadDataWithBaseURL(
                    targetLoad.baseUrl,
                    targetLoad.html,
                    "text/html",
                    "utf-8",
                    null,
                )

                null -> {
                    pendingRecoveryNotification = false
                }
            }
        }
    }

    private fun detachLifecycleObserver() {
        val owner = observedOwner
        val observer = lifecycleObserver
        if (owner != null && observer != null) {
            owner.lifecycle.removeObserver(observer)
        }
        observedOwner = null
        lifecycleObserver = null
    }

    private fun enterFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (fullscreenContainer != null) {
            callback.onCustomViewHidden()
            return
        }
        val decorView = activity.window.decorView as? ViewGroup ?: run {
            callback.onCustomViewHidden()
            return
        }
        val overlayContainer = FrameLayout(activity).apply {
            setBackgroundColor(Color.BLACK)
            isClickable = true
            isFocusable = true
            addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        decorView.addView(
            overlayContainer,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        fullscreenContainer = overlayContainer
        fullscreenCallback = callback
        previousOrientation = activity.requestedOrientation
        val insetsController = WindowCompat.getInsetsController(activity.window, decorView)
        previousBarBehavior = insetsController.systemBarsBehavior
        val insets = ViewCompat.getRootWindowInsets(decorView)
        previouslyVisibleBars = 0
        for (type in intArrayOf(WindowInsetsCompat.Type.statusBars(), WindowInsetsCompat.Type.navigationBars())) {
            if (insets?.isVisible(type) != false) previouslyVisibleBars = previouslyVisibleBars or type
        }
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
        pageLifecycle?.onFullscreenChanged(true)
    }

    private fun exitFullscreen(): Boolean {
        val overlayContainer = fullscreenContainer ?: return false
        fullscreenContainer = null
        (overlayContainer.parent as? ViewGroup)?.removeView(overlayContainer)
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        activity.requestedOrientation = previousOrientation
        val insetsController =
            WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        insetsController.systemBarsBehavior = previousBarBehavior
        insetsController.show(previouslyVisibleBars)
        ViewCompat.requestApplyInsets(activity.window.decorView)
        pageLifecycle?.onFullscreenChanged(false)
        return true
    }

    private fun isCurrentMainDocumentUrl(url: String?): Boolean {
        val candidate = url?.trim().orEmpty().substringBefore('#').trimEnd('/')
        if (candidate.isEmpty()) return false
        val main = ((lastLoad as? WebPageLoad.Url)?.url ?: webView?.url)
            .orEmpty()
            .trim()
            .substringBefore('#')
            .trimEnd('/')
        return main.isNotEmpty() && candidate == main
    }

    companion object {
        private const val MAX_SAVED_HISTORY_BYTES = 256 * 1024
        private const val MAX_RENDERER_RECOVERY_ATTEMPTS = 3
        const val ERROR_RENDERER_RECOVERY_EXHAUSTED = -10099

        private fun sslErrorDescription(primaryError: Int): String = when (primaryError) {
            SslError.SSL_DATE_INVALID -> "证书日期无效"
            SslError.SSL_EXPIRED -> "证书已过期"
            SslError.SSL_IDMISMATCH -> "证书域名不匹配"
            SslError.SSL_INVALID -> "证书无效"
            SslError.SSL_NOTYETVALID -> "证书尚未生效"
            SslError.SSL_UNTRUSTED -> "证书颁发机构不受信任"
            else -> "证书校验失败"
        }
    }
}

/** [WebPageHost] 的明确运行状态。 */
enum class WebHostState {
    READY,
    RECOVERING,
    FAILED,
    RELEASED,
}

/** 记录最近一次加载参数，供渲染进程异常退出重建 WebView 后自动恢复。 */
private sealed interface WebPageLoad {
    data class Url(val url: String) : WebPageLoad
    data class Html(val html: String, val baseUrl: String) : WebPageLoad
}
