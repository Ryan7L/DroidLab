package per.goweii.wanandroid.feature.reader

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.net.toUri
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.crayon.web.browser.WebAssetHost
import com.crayon.web.browser.WebPageHost
import com.crayon.web.browser.WebViewConfig
import com.crayon.web.reader.ReaderImageItem
import com.crayon.web.reader.ReaderRequestGuard
import com.crayon.web.reader.ReaderViewportRect
import com.crayon.web.reader.ReaderWebBridge
import com.crayon.web.theme.ReaderTypography
import com.crayon.web.util.ContentUtils
import com.google.android.gms.ads.AdSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.core.ad.BannerAdProvider
import per.goweii.wanandroid.core.ad.GoogleAdUnitIds
import per.goweii.wanandroid.core.auth.LoginGate
import per.goweii.wanandroid.core.config.RecommendLoader
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.copyText
import per.goweii.wanandroid.core.ext.openBrowser
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.tts.TtsPlaybackController
import per.goweii.wanandroid.core.tts.TtsSource
import per.goweii.wanandroid.core.web.policy.FallbackReaderNavigationPolicy
import per.goweii.wanandroid.core.web.policy.ReaderNavigationPolicy
import per.goweii.wanandroid.core.web.policy.UrlIdentity
import per.goweii.wanandroid.core.web.policy.WanCookieBridge
import per.goweii.wanandroid.core.web.reader.WanReaderHtmlRenderer
import per.goweii.wanandroid.core.web.reader.site.JuejinPageRecovery
import per.goweii.wanandroid.core.web.theme.Material3WebThemeSource
import per.goweii.wanandroid.databinding.ActivityReaderBinding
import per.goweii.wanandroid.feature.main.dialog.ArticleShareDialog
import per.goweii.wanandroid.feature.reader.delegate.ReaderDiscussionDelegate
import per.goweii.wanandroid.feature.reader.delegate.ReaderFloatIconsDelegate
import per.goweii.wanandroid.feature.reader.delegate.ReaderPreviewDelegate
import per.goweii.wanandroid.feature.reader.delegate.ReaderScrollProgressDelegate
import per.goweii.wanandroid.feature.reader.delegate.ReaderWebLifecycleDelegate
import per.goweii.wanandroid.feature.web.WebActivity
import per.goweii.wanandroid.feature.web.WebErrorViewBinder
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.toast.ToastMaker
import kotlin.coroutines.resume

/**
 * 文章阅读页（沉浸式无顶栏正文 + 左下角 M3 Speed-Dial 进度环浮球 + `:web-core` 引擎）：
 * - 业务状态收敛至 [ReaderViewModel]（[ReaderPageState] 互斥状态机、共享收藏仓库、Room 稍后读流、阅读进度恢复）；
 * - 遇到 HTTP 404/410/5xx 或主文档加载失败时展示共用 M3 错误页（支持重新加载与外部浏览器打开）。
 */
class ReaderActivity :
    BaseBindingActivity<ActivityReaderBinding>(ActivityReaderBinding::inflate) {
    
    private val ttsPlayback = TtsPlaybackController(this)
    
    private val viewModel: ReaderViewModel by viewModels {
        ReaderViewModel.factory(
            readerRepository = appContainer.readerRepository,
            articleActions = appContainer.articleActionDelegate,
            anchorStore = appContainer.discussionAnchorStore,
        )
    }
    
    private var pageHost: WebPageHost? = null
    private var fallbackPolicy: FallbackReaderNavigationPolicy? = null
    private lateinit var assetHost: WebAssetHost
    private lateinit var renderer: WanReaderHtmlRenderer
    private lateinit var bridge: ReaderWebBridge
    private lateinit var discussionDelegate: ReaderDiscussionDelegate
    private val themeSource = Material3WebThemeSource()
    
    private var articleId: Int = -1
    private var collectId: Int = -1
    private var isFallbackBrowserMode: Boolean = false
    private var lastFallbackUrl: String? = null
    private var recoveryJob: Job? = null
    
    private val motion by lazy { UiMotion(this) }
    private val scrollProgressDelegate: ReaderScrollProgressDelegate by lazy {
        ReaderScrollProgressDelegate(
            isActive = { !isFinishing && !isDestroyed },
            isFallbackMode = { isFallbackBrowserMode },
            currentWebView = { pageHost?.webView },
            fallbackContainer = { binding.wc },
            onProgressBarUpdate = { progress, animated ->
                binding.layoutReaderFloatBtn.pb.setProgressCompat(
                    progress,
                    animated && motion.enabled
                )
            },
            onReaderProgressReported = { percent ->
                viewModel.onReadProgressChanged(percent)
            },
        )
    }
    private val webLifecycleDelegate: ReaderWebLifecycleDelegate by lazy {
        ReaderWebLifecycleDelegate(
            progressDelegate = scrollProgressDelegate,
            callbacks = object : ReaderWebLifecycleDelegate.Callbacks {
                override fun hasActiveDocument(): Boolean =
                    viewModel.uiState.value.activeDocument != null
                
                override fun currentWebViewUrl(): String = pageHost?.webView?.url.orEmpty()
                
                override fun currentWebViewTitle(): String = pageHost?.webView?.title.orEmpty()
                
                override fun isBoundFallbackDocument(url: String): Boolean =
                    fallbackPolicy?.isBoundDocument(url) != false
                
                override fun onReaderPageFinished() {
                    discussionDelegate.onPageFinished(pageHost?.webView)
                    scrollProgressDelegate.syncReaderProgress(
                        pageHost?.webView,
                        allowShortComplete = viewModel.canAllowShortPageProgress(),
                    )
                    showArticleFooter()
                }
                
                override fun onReaderPageError(description: String) {
                    viewModel.switchToBrowserFallback(description)
                }
                
                override fun onReaderRendererRecovered() {
                    discussionDelegate.onRendererRecovered(
                        webView = pageHost?.webView,
                        content = viewModel.uiState.value.pageState as? ReaderPageState.Content,
                        sessionAnchor = viewModel.currentDiscussionAnchor(),
                        sessionProgress = viewModel.currentSessionProgressOrNull(),
                    )
                }
                
                override fun onReaderWebViewReady(webView: WebView) {
                    bridge.attach(webView)
                    discussionDelegate.attachWebView(webView)
                }
                
                override fun onReaderWebViewReleasing(webView: WebView) {
                    bridge.detach()
                    discussionDelegate.detachWebView()
                }
                
                override fun onFallbackPageStarted() {
                    recoveryJob?.cancel()
                }
                
                override fun onFallbackInitialPageFinished(resolvedUrl: String) {
                    fallbackPolicy?.onInitialPageFinished(resolvedUrl)
                }
                
                override fun onFallbackTitleResolved(title: String) {
                    viewModel.onFallbackTitleResolved(title)
                }
                
                override fun onFallbackTryRecoverJuejin(resolvedUrl: String) {
                    tryRecoverJuejin(resolvedUrl)
                }
                
                override fun onFallbackPageFinishedFooter() {
                    showArticleFooter()
                }
                
                override fun onFallbackPageError(
                    message: String,
                    httpStatusCode: Int?,
                    url: String
                ) {
                    viewModel.showPageError(
                        message = message,
                        httpStatusCode = httpStatusCode,
                        url = url.ifBlank { viewModel.resolvedUrl() },
                    )
                }
                
                override fun onNavigationBlocked() {
                    ToastMaker.showShort(getString(R.string.web_navigation_blocked))
                }
                
                override fun onRendererRecoveredToast() {
                    ToastMaker.showShort(getString(R.string.web_renderer_restarted))
                }
                
                override fun onOpenExternalDownload(url: String) {
                    this@ReaderActivity.openBrowser(url)
                }
            },
        )
    }
    private val floatIconsDelegate: ReaderFloatIconsDelegate by lazy {
        ReaderFloatIconsDelegate(
            binding
        )
    }
    private val previewDelegate: ReaderPreviewDelegate by lazy {
        ReaderPreviewDelegate(this, binding) { viewModel.resolvedTitle() }
    }
    
    override val applyDefaultBottomSystemBarInset: Boolean = false
    
    override fun applyInsets() {
        binding.root.applySystemBarsPadding(left = true, top = true, right = true, bottom = true)
    }
    
    override fun initView(savedInstanceState: Bundle?) {
        val initialUrl = intent.getStringExtra(EXTRA_URL).orEmpty()
            .ifBlank { intent.getStringExtra(EXTRA_COMPAT_URL).orEmpty() }
            .trim()
        val initialTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
            .ifBlank { intent.getStringExtra(EXTRA_COMPAT_TITLE).orEmpty() }
            .trim()
        articleId = intent.getIntExtra(EXTRA_ARTICLE_ID, -1)
        collectId = intent.getIntExtra(EXTRA_COLLECT_ID, -1)
        val initialCollected = intent.getBooleanExtra(EXTRA_COLLECTED, false) ||
                intent.getBooleanExtra(EXTRA_COMPAT_IS_COLLECTED, false)
        
        viewModel.initialize(
            url = initialUrl,
            title = initialTitle,
            articleId = articleId,
            collectId = collectId,
            collected = initialCollected,
        )
        
        switchCollectView(initialCollected, anim = false)
        setupFloatControls()
        setupReaderEngine()
        setupBackHandling()
    }
    
    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            if (binding.layoutReaderFloatBtn.cvCollect.isChecked != state.collected) {
                switchCollectView(state.collected, anim = false)
            }
            switchReadLaterIcon(state.readLater)
            
            when (val pageState = state.pageState) {
                is ReaderPageState.Loading -> {
                    WebErrorViewBinder.hide(binding.webErrorView)
                    scrollProgressDelegate.resetForNewPage(initialLoadingProgress = 20)
                }
                
                is ReaderPageState.Content -> {
                    WebErrorViewBinder.hide(binding.webErrorView)
                    discussionDelegate.onContentState(
                        state = pageState,
                        webView = pageHost?.webView,
                        restoreProgress = viewModel.resolveRestoreProgress(pageState),
                        restoreAnchor = viewModel.resolveRestoreAnchor(pageState),
                        loadFullHtml = { html ->
                            lastFallbackUrl = null
                            scrollProgressDelegate.resetForNewPage()
                            if (isFallbackBrowserMode || pageHost == null) {
                                mountReaderPageHost()
                            }
                            pageHost?.loadHtml(html, assetHost.assetUrl("reader/"))
                        },
                    )
                }
                
                is ReaderPageState.BrowserFallback -> {
                    WebErrorViewBinder.hide(binding.webErrorView)
                    if (lastFallbackUrl != pageState.url) {
                        lastFallbackUrl = pageState.url
                        scrollProgressDelegate.resetForNewPage()
                        discussionDelegate.resetForFallback()
                        mountBrowserFallbackHost(pageState.url)
                    }
                }
                
                is ReaderPageState.Error -> {
                    scrollProgressDelegate.resetForError()
                    renderErrorState(pageState)
                }
            }
        }
        
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is ReaderUiEvent.ShowMessage -> {
                    ToastMaker.showShort(event.text)
                    switchCollectView(viewModel.uiState.value.collected, anim = false)
                }
                
                is ReaderUiEvent.ShowMessageRes -> {
                    ToastMaker.showShort(getString(event.resId))
                }
                
                is ReaderUiEvent.CollectFeedback -> {
                    switchCollectView(event.collected, anim = true)
                }
            }
        }
    }
    
    override fun loadData() {
        viewModel.loadArticle(
            renderer = renderer,
            theme = themeSource.resolve(this),
            typography = readerTypography()
        )
        attachBottomAdIfNeeded()
    }
    
    private fun readerTypography() = ReaderTypography.from(
        readerFontSizeSp = DEFAULT_READER_FONT_SIZE_SP,
        systemFontScale = resources.configuration.fontScale,
    )
    
    override fun onPause() {
        floatIconsDelegate.cancelAnimations()
        discussionDelegate.flushAnchor(pageHost?.webView)
        viewModel.flushReadProgress()
        super.onPause()
    }
    
    override fun onDestroy() {
        scrollProgressDelegate.release()
        recoveryJob?.cancel()
        viewModel.flushReadProgress()
        floatIconsDelegate.cancelAnimations()
        pageHost?.release()
        pageHost = null
        fallbackPolicy = null
        super.onDestroy()
    }
    
    private fun setupReaderEngine() {
        assetHost = WebAssetHost(this)
        renderer = WanReaderHtmlRenderer(assetHost.assetUrl("reader/"))
        bridge = ReaderWebBridge(
            object : ReaderWebBridge.Callbacks {
                override fun onCopyCode(text: String) {
                    copyCode(text)
                }
                
                override fun onOpenCode(code: String, language: String?, title: String?) {
                    previewDelegate.openCodePreview(code, language, title)
                }
                
                override fun onOpenImages(
                    images: List<ReaderImageItem>,
                    index: Int,
                    originRect: ReaderViewportRect?,
                ) {
                    previewDelegate.openImagePreview(images, index, originRect)
                }
                
                override fun onProgress(percent: Float) {
                    scrollProgressDelegate.onReaderScrollProgress(percent)
                }
            },
        )
        discussionDelegate = ReaderDiscussionDelegate(
            onRetryAnswers = { viewModel.retryDiscussion(renderer) },
            onAnswerAnchor = { answerId, offsetPx ->
                viewModel.onDiscussionAnchorChanged(
                    answerId,
                    offsetPx
                )
            },
            onDiscussionDomApplied = { revision -> viewModel.onDiscussionDomApplied(revision) },
        )
        mountReaderPageHost()
    }
    
    private fun mountReaderPageHost() {
        recoveryJob?.cancel()
        pageHost?.release()
        fallbackPolicy = null
        isFallbackBrowserMode = false
        val readerPolicy = ReaderNavigationPolicy { url -> handleReaderLink(url) }
        pageHost = WebPageHost(
            activity = this,
            container = binding.wc,
            config = WebViewConfig.reader(),
            themeSource = themeSource,
            navigationPolicy = readerPolicy,
            requestInterceptors = listOf(ReaderRequestGuard()),
            assetHost = assetHost,
            pageLifecycle = webLifecycleDelegate.readerLifecycle,
        ).also { it.attachTo(this) }
    }
    
    /** 正文提取失败时无缝切至原网页浏览器内核；用户点击其他文章链接时交给 [WebActivity] 防止身份错位。 */
    private fun mountBrowserFallbackHost(url: String) {
        if (isFinishing || isDestroyed) return
        scrollProgressDelegate.onFallbackPageStarted()
        pageHost?.release()
        isFallbackBrowserMode = true
        val policy = FallbackReaderNavigationPolicy(
            initialUrl = url,
            onOpenExternalPage = { targetUrl ->
                WebActivity.start(this, targetUrl)
            },
        )
        fallbackPolicy = policy
        pageHost = WebPageHost(
            activity = this,
            container = binding.wc,
            config = WebViewConfig.browser(),
            themeSource = themeSource,
            navigationPolicy = policy,
            requestInterceptors = listOf(WanCookieBridge.SyncInterceptor()),
            pageLifecycle = webLifecycleDelegate.browserFallbackLifecycle,
        ).also {
            it.attachTo(this)
            it.loadUrl(url)
        }
    }
    
    private fun tryRecoverJuejin(url: String) {
        val fallback =
            viewModel.uiState.value.pageState as? ReaderPageState.BrowserFallback ?: return
        if (!fallback.allowArticleRecovery || !JuejinPageRecovery.samePost(
                fallback.url,
                url
            )
        ) return
        val web = pageHost?.webView ?: return
        if (recoveryJob?.isActive == true) return
        fun isCurrentPage() = !isFinishing && !isDestroyed && isFallbackBrowserMode &&
                pageHost?.webView === web && JuejinPageRecovery.samePost(
            fallback.url,
            web.url.orEmpty()
        )
        
        recoveryJob = lifecycleScope.launch {
            try {
                val article = JuejinPageRecovery.recover(fallback.url, url) { script ->
                    if (!isCurrentPage()) throw CancellationException("掘金文章页面已切换")
                    suspendCancellableCoroutine { continuation ->
                        web.evaluateJavascript(script) { raw ->
                            if (continuation.isActive) continuation.resume(raw)
                        }
                    }
                } ?: return@launch
                if (!isCurrentPage()) return@launch
                viewModel.restoreJuejinArticle(
                    fallback,
                    article,
                    renderer,
                    themeSource.resolve(this@ReaderActivity),
                    readerTypography(),
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                AppLogger.w("掘金正文恢复失败，保留原网页", error, tag = "ReaderActivity")
            }
        }
    }
    
    private fun setupFloatControls() {
        floatIconsDelegate.bindControls(
            object : ReaderFloatIconsDelegate.Callbacks {
                override fun onShare() = shareQrcode()
                override fun onReadLater() = viewModel.toggleReadLater()
                override fun onOpenOriginal() = openOriginalPage()
                override fun onListen() = startListen()
                override fun isLoggedIn(): Boolean = LoginGate.requireLogin(this@ReaderActivity)
                override fun onCollectChecked(checked: Boolean) {
                    if (checked) viewModel.collectArticle() else viewModel.uncollectArticle()
                }
                
                override fun onCollectBlocked() =
                    switchCollectView(viewModel.uiState.value.collected, anim = false)
                
                override fun onDoubleTapCollect() {
                    changeRevealLayoutCenterXY(
                        binding.layoutReaderFloatBtn.rl.width * 0.5f,
                        binding.layoutReaderFloatBtn.rl.height * 0.5f,
                    )
                    viewModel.collectArticle()
                }
            },
        )
    }
    
    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (floatIconsDelegate.isVisible) {
                        floatIconsDelegate.toggle()
                        return
                    }
                    if (isFallbackBrowserMode && pageHost?.handleBackPressed() == true) {
                        return
                    }
                    val content = viewModel.uiState.value.pageState as? ReaderPageState.Content
                    if (!content?.discussion?.answers.isNullOrEmpty()) {
                        discussionDelegate.tryCloseIndexDialog(pageHost?.webView) {
                            if (!isDestroyed) finish()
                        }
                        return
                    }
                    finish()
                }
            },
        )
    }
    
    private fun openOriginalPage() {
        val url = viewModel.resolvedUrl()
        if (url.isBlank()) return
        WebActivity.start(
            context = this,
            url = url,
            title = viewModel.resolvedTitle(),
            articleId = articleId,
            collectId = collectId,
            collected = viewModel.uiState.value.collected,
            fromReader = true,
        )
    }
    
    private fun shareQrcode() {
        val currentDoc = viewModel.uiState.value.activeDocument
        if (currentDoc != null) {
            val covers = currentDoc.imageUrls.take(6)
            val title = viewModel.resolvedTitle()
            val desc = currentDoc.plainText.trim().take(120)
            ArticleShareDialog.show(this, covers, title, desc, viewModel.resolvedUrl())
            return
        }
        val url = viewModel.resolvedUrl()
        val fallbackTitle = viewModel.resolvedTitle()
        val webView = pageHost?.webView
        if (webView == null) {
            ArticleShareDialog.show(this, emptyList(), fallbackTitle, "", url)
            return
        }
        webView.evaluateJavascript(JS_EXTRACT_SHARE_INFO) { raw ->
            if (isFinishing || isDestroyed) return@evaluateJavascript
            val parsed = runCatching {
                val jsonText = JSONArray("[$raw]").optString(0)
                JSONObject(jsonText)
            }.getOrNull()
            val title = parsed?.optString("title")?.takeIf { it.isNotBlank() } ?: fallbackTitle
            val desc = parsed?.optString("desc").orEmpty()
            val covers = mutableListOf<String>()
            val imgArray = parsed?.optJSONArray("covers")
            if (imgArray != null) {
                for (i in 0 until imgArray.length()) {
                    val src = imgArray.optString(i)
                    if (src.isNotBlank()) covers += src
                }
            }
            ArticleShareDialog.show(this, covers, title, desc, url)
        }
    }
    
    private fun startListen() {
        val content = viewModel.uiState.value.pageState as? ReaderPageState.Content
        if (content != null) {
            val currentDoc = content.document
            val source = TtsSource(
                url = viewModel.resolvedUrl(),
                cover = currentDoc.coverUrl,
                title = viewModel.resolvedTitle().takeIf { it.isNotBlank() },
                html = content.discussion?.speechHtml(currentDoc) ?: currentDoc.contentHtml,
            )
            playOrQueueTts(source)
            return
        }
        val webView = pageHost?.webView ?: return
        val fallbackUrl = viewModel.resolvedUrl()
        val fallbackTitle = viewModel.resolvedTitle()
        webView.evaluateJavascript(JS_EXTRACT_HTML) { raw ->
            if (isFinishing || isDestroyed) return@evaluateJavascript
            val html = runCatching { JSONArray("[$raw]").optString(0) }.getOrNull().orEmpty()
            if (html.isBlank()) return@evaluateJavascript
            val source = TtsSource(
                url = webView.url?.takeIf { it.isNotBlank() } ?: fallbackUrl,
                cover = null,
                title = webView.title?.takeIf { it.isNotBlank() }
                    ?: fallbackTitle.takeIf { it.isNotBlank() },
                html = html,
            )
            playOrQueueTts(source)
        }
    }
    
    private fun playOrQueueTts(source: TtsSource) {
        ttsPlayback.playOrQueue(
            source.copy(
                fromReader = true,
                articleId = articleId,
                collectId = collectId,
                collected = viewModel.uiState.value.collected,
            ),
        )
    }
    
    private fun handleReaderLink(url: String) {
        if (ContentUtils.isHttpOrHttps(url)) {
            val activeDoc = viewModel.uiState.value.activeDocument
            val isCurrentArticle = UrlIdentity.isSameLogicalUrl(url, viewModel.resolvedUrl()) ||
                    (activeDoc != null && UrlIdentity.isSameLogicalUrl(url, activeDoc.finalUrl))
            if (isCurrentArticle) {
                openOriginalPage()
            } else {
                WebActivity.start(this, url)
            }
            return
        }
        val scheme = url.toUri().scheme?.lowercase()
        if (scheme in ALLOWED_EXTERNAL_SCHEMES) {
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                        addCategory(Intent.CATEGORY_BROWSABLE)
                    },
                )
            } catch (_: ActivityNotFoundException) {
                ToastMaker.showShort(getString(R.string.web_external_unavailable))
            } catch (_: Exception) {
                ToastMaker.showShort(getString(R.string.web_external_unavailable))
            }
        }
    }
    
    private fun renderErrorState(error: ReaderPageState.Error) {
        val targetUrl = error.url.ifBlank { viewModel.resolvedUrl() }
        WebErrorViewBinder.show(
            binding = binding.webErrorView,
            statusCode = error.httpStatusCode,
            description = error.message,
            url = targetUrl,
            onRetry = {
                lastFallbackUrl = null
                viewModel.loadArticle(
                    renderer = renderer,
                    theme = themeSource.resolve(this),
                    typography = readerTypography(),
                    forceRefresh = true,
                )
            },
            onOpenBrowser = { url ->
                if (ContentUtils.isHttpOrHttps(url)) openBrowser(url)
            },
        )
    }
    
    private fun copyCode(text: String) {
        copyText(text)
        ToastMaker.showShort(getString(R.string.reader_code_copied))
    }
    
    private fun showArticleFooter() {
        RecommendLoader.getInstance().getRecommend { recommend ->
            recommend?.articleFooter?.let { articleFooter ->
                binding.llFooter.isVisible = true
                binding.tvFooterTitle.isVisible = articleFooter.title.isNotBlank()
                binding.tvFooterTitle.text = articleFooter.title
                binding.ivFooterImage.isVisible = articleFooter.imageUrl.isNotBlank()
                if (articleFooter.imageUrl.isNotEmpty()) {
                    ImageLoader.image(binding.ivFooterImage, articleFooter.imageUrl)
                    binding.ivFooterImage.setOnClickListener {
                        Router.routeTo(articleFooter.route)
                    }
                }
            }
        }
    }
    
    private fun attachBottomAdIfNeeded() {
        if (!appContainer.activationManager.isCurrentUserActivated()) {
            binding.flAdContainer.isVisible = false
            binding.llAd.doOnPreDraw {
                val width = (binding.llAd.width / resources.displayMetrics.density).toInt()
                BannerAdProvider(
                    this,
                    this,
                    adUnitId = GoogleAdUnitIds.ARTICLE_DETAILS_BOTTOM_BANNER_AD,
                    adSize = AdSize.getCurrentOrientationInlineAdaptiveBannerAdSize(this, width),
                ).apply {
                    onAdLoaded = {
                        binding.flAdContainer.isVisible = true
                    }
                }.attachToContainer(binding.flAdContainer)
            }
        }
    }
    
    private fun changeRevealLayoutCenterXY(x: Float, y: Float) {
        binding.layoutReaderFloatBtn.rl.setCenter(x, y)
        binding.layoutReaderFloatBtn.cvCollect.setCenter(x, y)
    }
    
    private fun switchCollectView(collected: Boolean, anim: Boolean = true) {
        binding.layoutReaderFloatBtn.rl.setChecked(collected, anim && motion.enabled)
        binding.layoutReaderFloatBtn.cvCollect.setChecked(collected, anim && motion.enabled)
        binding.layoutReaderFloatBtn.tvCollectTip.setText(
            if (collected) R.string.reader_float_collected else R.string.reader_float_collect,
        )
    }
    
    private fun switchReadLaterIcon(readLater: Boolean) {
        val iconView = binding.layoutReaderFloatBtn.aivReadLater
        val tintAttr = if (readLater) {
            androidx.appcompat.R.attr.colorPrimary
        } else {
            com.google.android.material.R.attr.colorOnSurface
        }
        iconView.imageTintList = ColorStateList.valueOf(iconView.themeColor(tintAttr))
    }
    
    companion object {
        private const val EXTRA_URL = "url"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_ARTICLE_ID = "articleId"
        private const val EXTRA_COLLECT_ID = "collectId"
        private const val EXTRA_COLLECTED = "collected"
        private const val EXTRA_USER_NAME = "user_name"
        private const val EXTRA_USER_ID = "user_id"
        
        private const val EXTRA_COMPAT_URL = "extra_reader_url"
        private const val EXTRA_COMPAT_TITLE = "extra_reader_title"
        private const val EXTRA_COMPAT_IS_COLLECTED = "extra_reader_is_collected"
        
        private const val DEFAULT_READER_FONT_SIZE_SP = 16
        
        private const val JS_EXTRACT_HTML =
            "(function(){return document.documentElement?document.documentElement.outerHTML:'';})()"
        private const val JS_EXTRACT_SHARE_INFO =
            "(function(){var t=document.title||'';var d='';var m=document.querySelector('meta[name=description],meta[property=\"og:description\"]');if(m&&m.content)d=m.content;var cs=[];var imgs=document.images||[];for(var i=0;i<imgs.length&&cs.length<6;i++){var s=imgs[i].currentSrc||imgs[i].src;if(s&&s.indexOf('http')===0&&cs.indexOf(s)<0)cs.push(s);}return JSON.stringify({title:t,desc:d,covers:cs});})()"
        
        private val ALLOWED_EXTERNAL_SCHEMES = setOf("mailto", "tel", "sms", "geo", "market")
        
        @JvmStatic
        fun start(
            context: Context,
            url: String,
            title: String = "",
            articleId: Int = -1,
            collected: Boolean = false,
            userName: String = "",
            userId: Int = -1,
            collectId: Int = -1,
        ) {
            context.startActivity(
                Intent(context, ReaderActivity::class.java).apply {
                    putExtra(EXTRA_URL, url)
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_ARTICLE_ID, articleId)
                    putExtra(EXTRA_COLLECT_ID, collectId)
                    putExtra(EXTRA_COLLECTED, collected)
                    putExtra(EXTRA_USER_NAME, userName)
                    putExtra(EXTRA_USER_ID, userId)
                },
            )
        }
        
        fun createIntent(
            context: Context,
            url: String,
            title: String? = null,
            articleId: Int = -1,
            isCollected: Boolean = false,
            collectId: Int = -1,
        ): Intent = Intent(context, ReaderActivity::class.java).apply {
            putExtra(EXTRA_URL, url)
            if (!title.isNullOrBlank()) putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_ARTICLE_ID, articleId)
            putExtra(EXTRA_COLLECTED, isCollected)
            putExtra(EXTRA_COLLECT_ID, collectId)
        }
    }
}
