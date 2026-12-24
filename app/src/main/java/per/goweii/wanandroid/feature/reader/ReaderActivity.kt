package per.goweii.wanandroid.feature.reader

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.webkit.WebView
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.app.ActivityOptionsCompat
import androidx.core.net.toUri
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.crayon.web.browser.WebAssetHost
import com.crayon.web.browser.WebDownloadRequest
import com.crayon.web.browser.WebPageHost
import com.crayon.web.browser.WebPageLifecycle
import com.crayon.web.browser.WebViewConfig
import com.crayon.web.reader.ReaderImageItem
import com.crayon.web.reader.ReaderRequestGuard
import com.crayon.web.reader.ReaderViewportRect
import com.crayon.web.reader.ReaderWebBridge
import com.crayon.web.theme.ReaderTypography
import com.crayon.web.util.ContentUtils
import com.google.android.gms.ads.AdSize
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.web.policy.FallbackReaderNavigationPolicy
import per.goweii.wanandroid.core.web.policy.ReaderNavigationPolicy
import per.goweii.wanandroid.core.web.policy.UrlIdentity
import per.goweii.wanandroid.core.web.policy.WanCookieBridge
import per.goweii.wanandroid.core.web.reader.WanReaderHtmlRenderer
import per.goweii.wanandroid.core.web.reader.site.JuejinPageRecovery
import per.goweii.wanandroid.core.web.theme.Material3WebThemeSource
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ad.BannerAdProvider
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.theme.ThemeModeManager
import per.goweii.wanandroid.core.tts.TtsManager
import per.goweii.wanandroid.core.tts.TtsSource
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.core.util.openBrowser
import per.goweii.wanandroid.core.ext.invisible
import per.goweii.wanandroid.core.ext.visible
import per.goweii.wanandroid.databinding.ActivityArticleBinding
import per.goweii.wanandroid.feature.main.dialog.ArticleShareDialog
import per.goweii.wanandroid.feature.main.utils.FloatIconTouchListener
import per.goweii.wanandroid.feature.reader.delegate.ReaderDiscussionDelegate
import per.goweii.wanandroid.feature.reader.preview.CodePreviewActivity
import per.goweii.wanandroid.feature.reader.preview.ImagePreviewActivity
import per.goweii.wanandroid.feature.web.WebActivity
import per.goweii.wanandroid.core.ad.GoogleAdUnitIds
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.core.config.RecommendManager
import per.goweii.wanandroid.core.auth.UserUtils
import per.goweii.wanandroid.ui.widget.CollectView

/**
 * 文章阅读页：
 * - 完整保留老版 DroidLab UI 外壳（[ActivityArticleBinding] + 轻量 [WebViewFooterLayout] + 左下角浮球）；
 * - 业务状态收敛至 [ReaderViewModel]（[ReaderPageState] 互斥状态机、共享收藏仓库、Room 稍后读流、阅读进度恢复）；
 * - 底层阅读引擎使用 `:web-core`，降级原网页通过 [FallbackReaderNavigationPolicy] 防止文章身份错位。
 */
class ReaderActivity :
    BaseBindingActivity<ActivityArticleBinding>(ActivityArticleBinding::inflate),
    SwipeBackAbility.Direction,
    SwipeBackAbility.ForceEdge {

    private data class FloatIcon(
        val container: View,
        val shadow: View,
        val icon: View,
        val tip: View,
        var tipAnim: Animator? = null,
    )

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

    private var floatIconsVisible: Boolean = false
    private var floatIconsAnim: AnimatorSet? = null
    private val floatIcons: List<FloatIcon> by lazy {
        listOf(
            FloatIcon(
                binding.activityArticleFloatBtn.rlIconCollect,
                binding.activityArticleFloatBtn.slCollect,
                binding.activityArticleFloatBtn.cvCollect,
                binding.activityArticleFloatBtn.tvCollectTip,
            ),
            FloatIcon(
                binding.activityArticleFloatBtn.rlIconReadLater,
                binding.activityArticleFloatBtn.slReadLater,
                binding.activityArticleFloatBtn.aivReadLater,
                binding.activityArticleFloatBtn.tvReadLaterTip,
            ),
            FloatIcon(
                binding.activityArticleFloatBtn.rlIconListen,
                binding.activityArticleFloatBtn.slListen,
                binding.activityArticleFloatBtn.aivListen,
                binding.activityArticleFloatBtn.tvListenTip,
            ),
            FloatIcon(
                binding.activityArticleFloatBtn.rlIconOpen,
                binding.activityArticleFloatBtn.slOpen,
                binding.activityArticleFloatBtn.aivOpen,
                binding.activityArticleFloatBtn.tvOpenTip,
            ),
            FloatIcon(
                binding.activityArticleFloatBtn.rlIconShare,
                binding.activityArticleFloatBtn.slShare,
                binding.activityArticleFloatBtn.aivShare,
                binding.activityArticleFloatBtn.tvShareTip,
            ),
        )
    }

    @SwipeBackDirection
    override fun swipeBackDirection(): Int = SwipeBackDirection.RIGHT

    override fun swipeBackForceEdge(): Boolean = true

    override fun initView(savedInstanceState: Bundle?) {
        EdgeToEdgeUtils.applyTopSpacer(binding.ab)
        EdgeToEdgeUtils.setDarkStatusIcons(this, !ThemeModeManager.isDarkMode(this))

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
            if (binding.activityArticleFloatBtn.cvCollect.isChecked != state.collected) {
                switchCollectView(state.collected, anim = false)
            }
            switchReadLaterIcon(state.readLater)

            when (val pageState = state.pageState) {
                is ReaderPageState.Loading -> {
                    updateProgress(20)
                }

                is ReaderPageState.Content -> {
                    discussionDelegate.onContentState(
                        state = pageState,
                        webView = pageHost?.webView,
                        loadFullHtml = { html ->
                            lastFallbackUrl = null
                            if (isFallbackBrowserMode || pageHost == null) {
                                mountReaderPageHost()
                            }
                            pageHost?.loadHtml(html, assetHost.assetUrl("reader/"))
                        },
                    )
                }

                is ReaderPageState.BrowserFallback -> {
                    if (lastFallbackUrl != pageState.url) {
                        lastFallbackUrl = pageState.url
                        discussionDelegate.resetForFallback()
                        mountBrowserFallbackHost(pageState.url)
                    }
                }

                is ReaderPageState.Error -> {
                    updateProgress(0)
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
        viewModel.loadArticle(renderer = renderer, theme = themeSource.resolve(this), typography = readerTypography())
        attachBottomAdIfNeeded()
    }

    private fun readerTypography() = ReaderTypography.from(
        readerFontSizeSp = DEFAULT_READER_FONT_SIZE_SP,
        systemFontScale = resources.configuration.fontScale,
    )

    override fun onPause() {
        discussionDelegate.flushAnchor(pageHost?.webView)
        viewModel.flushReadProgress()
        super.onPause()
    }

    override fun onDestroy() {
        recoveryJob?.cancel()
        viewModel.flushReadProgress()
        floatIconsAnim?.cancel()
        floatIcons.forEach { it.tipAnim?.cancel() }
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
                    openCodePreview(code, language, title)
                }

                override fun onOpenImages(
                    images: List<ReaderImageItem>,
                    index: Int,
                    originRect: ReaderViewportRect?,
                ) {
                    openImagePreview(images, index, originRect)
                }

                override fun onProgress(percent: Float) {
                    viewModel.onReadProgressChanged(percent)
                }
            },
        )
        discussionDelegate = ReaderDiscussionDelegate(
            onRetryAnswers = { viewModel.retryDiscussion(renderer) },
            onAnswerAnchor = { answerId, offsetPx -> viewModel.onDiscussionAnchorChanged(answerId, offsetPx) },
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
            pageLifecycle = readerPageLifecycle,
        ).also { it.attachTo(this) }
    }

    /** 正文提取失败时无缝切至原网页浏览器内核；用户点击其他文章链接时交给 [WebActivity] 防止身份错位。 */
    private fun mountBrowserFallbackHost(url: String) {
        if (isFinishing || isDestroyed) return
        pageHost?.release()
        isFallbackBrowserMode = true
        updateProgress(15)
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
            pageLifecycle = browserFallbackLifecycle,
        ).also {
            it.attachTo(this)
            it.loadUrl(url)
        }
    }

    private val readerPageLifecycle = object : WebPageLifecycle {
        override fun onPageStarted(url: String) {
            if (viewModel.uiState.value.activeDocument != null) {
                updateProgress(65)
            }
        }

        override fun onPageFinished(url: String) {
            updateProgress(0)
            discussionDelegate.onPageFinished(pageHost?.webView)
            showArticleFooter()
        }

        override fun onProgressChanged(progress: Int) {
            if (viewModel.uiState.value.activeDocument != null) {
                updateProgress(if (progress in 1..99) (50 + progress / 2) else 0)
            }
        }

        override fun onPageError(errorCode: Int, description: String, url: String) {
            updateProgress(0)
            viewModel.switchToBrowserFallback(description)
        }

        override fun onNavigationBlocked(url: String) {
            updateProgress(0)
            ToastMaker.showShort(getString(R.string.web_navigation_blocked))
        }

        override fun onRendererRecovered() {
            discussionDelegate.onRendererRecovered(
                webView = pageHost?.webView,
                content = viewModel.uiState.value.pageState as? ReaderPageState.Content,
                sessionAnchor = viewModel.currentDiscussionAnchor(),
                sessionProgress = viewModel.currentSessionProgress(),
            )
            ToastMaker.showShort(getString(R.string.web_renderer_restarted))
        }

        override fun onWebViewReady(webView: WebView) {
            bridge.attach(webView)
            discussionDelegate.attachWebView(webView)
        }

        override fun onWebViewReleasing(webView: WebView) {
            bridge.detach()
            discussionDelegate.detachWebView()
        }
    }

    private val browserFallbackLifecycle = object : WebPageLifecycle {
        override fun onPageStarted(url: String) {
            recoveryJob?.cancel()
            updateProgress(15)
        }

        override fun onPageFinished(url: String) {
            updateProgress(0)
            val resolvedUrl = pageHost?.webView?.url?.takeIf { it.isNotBlank() } ?: url
            fallbackPolicy?.onInitialPageFinished(resolvedUrl)
            if (fallbackPolicy?.isBoundDocument(resolvedUrl) != false) {
                pageHost?.webView?.title?.takeIf { it.isNotBlank() }?.let { resolvedTitle ->
                    viewModel.onFallbackTitleResolved(resolvedTitle)
                }
                tryRecoverJuejin(resolvedUrl)
            }
            showArticleFooter()
        }

        override fun onProgressChanged(progress: Int) {
            updateProgress(if (progress in 1..99) progress else 0)
        }

        override fun onPageError(errorCode: Int, description: String, url: String) {
            updateProgress(0)
            if (description.isNotBlank()) {
                ToastMaker.showShort(description)
            }
        }

        override fun onNavigationBlocked(url: String) {
            updateProgress(0)
            ToastMaker.showShort(getString(R.string.web_navigation_blocked))
        }

        override fun onRendererRecovered() {
            ToastMaker.showShort(getString(R.string.web_renderer_restarted))
        }

        override fun onDownloadRequested(request: WebDownloadRequest) {
            if (ContentUtils.isHttpOrHttps(request.url)) {
                this@ReaderActivity.openBrowser(request.url)
            }
        }

        override fun onTitleChanged(title: String) {
            val currentUrl = pageHost?.webView?.url.orEmpty()
            if (title.isNotBlank() && (currentUrl.isBlank() || fallbackPolicy?.isBoundDocument(currentUrl) != false)) {
                viewModel.onFallbackTitleResolved(title)
            }
        }
    }

    private fun tryRecoverJuejin(url: String) {
        val fallback = viewModel.uiState.value.pageState as? ReaderPageState.BrowserFallback ?: return
        if (!fallback.allowArticleRecovery || !JuejinPageRecovery.samePost(fallback.url, url)) return
        val web = pageHost?.webView ?: return
        if (recoveryJob?.isActive == true) return
        fun isCurrentPage() = !isFinishing && !isDestroyed && isFallbackBrowserMode &&
            pageHost?.webView === web && JuejinPageRecovery.samePost(fallback.url, web.url.orEmpty())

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
                    fallback, article, renderer, themeSource.resolve(this@ReaderActivity), readerTypography(),
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                AppLogger.w("掘金正文恢复失败，保留原网页", error, tag = "ReaderActivity")
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupFloatControls() {
        val icons = floatIcons.map { FloatIconTouchListener.Icon(it.icon) }
        binding.activityArticleFloatBtn.vBack.setOnTouchListener(
            FloatIconTouchListener(
                icons,
                object : FloatIconTouchListener.OnFloatTouchedListener {
                    override fun onTouched(v: View?) {
                        val matched = floatIcons.firstOrNull { it.icon == v }
                        doFloatTipAnim(matched)
                    }
                },
            ),
        )
        binding.activityArticleFloatBtn.vBack.setOnClickListener {
            if (floatIconsVisible) {
                toggleFloatIcons()
            } else {
                onBackPressedDispatcher.onBackPressed()
            }
        }
        binding.activityArticleFloatBtn.vBack.setOnLongClickListener {
            toggleFloatIcons()
            true
        }
        binding.activityArticleFloatBtn.aivShare.setOnClickListener {
            shareQrcode()
            if (floatIconsVisible) toggleFloatIcons()
        }
        binding.activityArticleFloatBtn.aivReadLater.setOnClickListener {
            viewModel.toggleReadLater()
            if (floatIconsVisible) toggleFloatIcons()
        }
        binding.activityArticleFloatBtn.aivOpen.setOnClickListener {
            openOriginalPage()
            if (floatIconsVisible) toggleFloatIcons()
        }
        binding.activityArticleFloatBtn.cvCollect.setOnClickListener(CollectView.OnClickListener { view ->
            if (!UserUtils.getInstance().doIfLogin(this)) {
                switchCollectView(viewModel.uiState.value.collected, anim = false)
                if (floatIconsVisible) toggleFloatIcons()
                return@OnClickListener
            }
            if (view.isChecked) {
                viewModel.collectArticle()
            } else {
                viewModel.uncollectArticle()
            }
            if (floatIconsVisible) toggleFloatIcons()
        })
        binding.activityArticleFloatBtn.aivListen.setOnClickListener {
            startListen()
            if (floatIconsVisible) toggleFloatIcons()
        }
        binding.wc.setOnTouchDownListener {
            if (floatIconsVisible) toggleFloatIcons()
        }
        binding.wc.setOnDoubleClickListener { _, _ ->
            if (UserUtils.getInstance().doIfLogin(this)) {
                changeRevealLayoutCenterXY(
                    binding.activityArticleFloatBtn.rl.width * 0.5f,
                    binding.activityArticleFloatBtn.rl.height * 0.5f,
                )
                viewModel.collectArticle()
            }
        }
    }

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (floatIconsVisible) {
                        toggleFloatIcons()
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

    private fun updateProgress(progress: Int) {
        binding.activityArticleFloatBtn.pb.progress = progress.coerceIn(0, 100)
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
                title = webView.title?.takeIf { it.isNotBlank() } ?: fallbackTitle.takeIf { it.isNotBlank() },
                html = html,
            )
            playOrQueueTts(source)
        }
    }

    private fun playOrQueueTts(source: TtsSource) {
        val ttsManager = TtsManager.getInstance(this)
        if (!ttsManager.isSpeaking) {
            ttsManager.playSource(source)
        } else {
            ttsManager.addSource(source)
        }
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

    private fun copyCode(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("code", text))
        ToastMaker.showShort(getString(R.string.reader_code_copied))
    }

    private fun openCodePreview(code: String, language: String?, sectionTitle: String?) {
        if (code.isBlank()) return
        val intent = CodePreviewActivity.createIntent(
            context = this,
            code = code,
            language = language,
            sectionTitle = sectionTitle,
            articleTitle = viewModel.resolvedTitle(),
        )
        val options = ActivityOptionsCompat.makeCustomAnimation(
            this,
            R.anim.preview_enter,
            R.anim.preview_hold,
        )
        startActivity(intent, options.toBundle())
    }

    private fun openImagePreview(
        images: List<ReaderImageItem>,
        index: Int,
        originRect: ReaderViewportRect?,
    ) {
        if (images.isEmpty()) return
        val screenRect = originRect?.let(::mapViewportRectToScreen)
        val intent = ImagePreviewActivity.createIntent(
            context = this,
            images = images,
            initialIndex = index,
            articleTitle = viewModel.resolvedTitle(),
            originRect = screenRect,
        )
        val options = ActivityOptionsCompat.makeCustomAnimation(this, 0, 0)
        startActivity(intent, options.toBundle())
    }

    private fun mapViewportRectToScreen(rect: ReaderViewportRect): Rect? {
        val container = binding.wc
        if (container.width <= 0 || container.height <= 0 || rect.viewportWidth <= 0f) return null
        val containerScreenLocation = IntArray(2)
        container.getLocationOnScreen(containerScreenLocation)
        val scale = container.width.toFloat() / rect.viewportWidth
        val left = (containerScreenLocation[0] + rect.left * scale).roundToInt()
        val top = (containerScreenLocation[1] + rect.top * scale).roundToInt()
        val right = (containerScreenLocation[0] + (rect.left + rect.width) * scale).roundToInt()
        val bottom = (containerScreenLocation[1] + (rect.top + rect.height) * scale).roundToInt()
        return if (right > left && bottom > top) Rect(left, top, right, bottom) else null
    }

    private fun showArticleFooter() {
        RecommendManager.getInstance().getRecommend { recommend ->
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
        binding.activityArticleFloatBtn.rl.setCenter(x, y)
        binding.activityArticleFloatBtn.cvCollect.setCenter(x, y)
    }

    private fun switchCollectView(collected: Boolean, anim: Boolean = true) {
        binding.activityArticleFloatBtn.rl.setChecked(collected, anim)
        binding.activityArticleFloatBtn.cvCollect.setChecked(collected, anim)
    }

    private fun switchReadLaterIcon(readLater: Boolean) {
        binding.activityArticleFloatBtn.aivReadLater.setImageResource(
            if (readLater) R.drawable.ic_read_later_added else R.drawable.ic_read_later,
        )
    }

    private fun doFloatTipAnim(floatIconOnTouched: FloatIcon?) {
        floatIcons.forEach { floatIcon ->
            floatIcon.tipAnim?.cancel()
            if (floatIconOnTouched == floatIcon) {
                floatIcon.tipAnim = AnimatorSet().apply {
                    duration = 200L
                    interpolator = DecelerateInterpolator()
                    val fromX = if (floatIcon.tip.translationX == 0f) {
                        -floatIcon.icon.width.toFloat()
                    } else {
                        floatIcon.tip.translationX
                    }
                    val fromA = if (floatIcon.tip.alpha == 1f) 0f else floatIcon.tip.alpha
                    playTogether(
                        ObjectAnimator.ofFloat(floatIcon.tip, "translationX", fromX, 0f),
                        ObjectAnimator.ofFloat(floatIcon.tip, "alpha", fromA, 1f),
                    )
                    addListener(object : Animator.AnimatorListener {
                        override fun onAnimationStart(animation: Animator) {
                            floatIcon.tip.visible()
                        }

                        override fun onAnimationRepeat(animation: Animator) = Unit
                        override fun onAnimationEnd(animation: Animator) = Unit
                        override fun onAnimationCancel(animation: Animator) = Unit
                    })
                }
            } else {
                floatIcon.tipAnim = AnimatorSet().apply {
                    duration = 200L
                    interpolator = DecelerateInterpolator()
                    val fromX = floatIcon.tip.translationX
                    val fromA = floatIcon.tip.alpha
                    playTogether(
                        ObjectAnimator.ofFloat(
                            floatIcon.tip,
                            "translationX",
                            fromX,
                            -floatIcon.icon.width.toFloat(),
                        ),
                        ObjectAnimator.ofFloat(floatIcon.tip, "alpha", fromA, 0f),
                    )
                    addListener(object : Animator.AnimatorListener {
                        private var endByCancel = false

                        override fun onAnimationStart(animation: Animator) {
                            floatIcon.tip.visible()
                        }

                        override fun onAnimationRepeat(animation: Animator) = Unit

                        override fun onAnimationEnd(animation: Animator) {
                            if (!endByCancel && floatIcon.tip.translationX != 0f) {
                                floatIcon.tip.invisible()
                            }
                        }

                        override fun onAnimationCancel(animation: Animator) {
                            endByCancel = true
                        }
                    })
                }
            }
            floatIcon.tipAnim?.start()
        }
    }

    private fun toggleFloatIcons() {
        floatIconsVisible = !floatIconsVisible
        if (!floatIconsVisible) {
            doFloatTipAnim(null)
        }
        floatIconsAnim?.cancel()
        floatIconsAnim = AnimatorSet().apply {
            val anims = mutableListOf<Animator>()
            anims.add(
                ObjectAnimator.ofFloat(
                    binding.activityArticleFloatBtn.flBack,
                    "rotation",
                    binding.activityArticleFloatBtn.flBack.rotation,
                    if (floatIconsVisible) 360f else 0f,
                ).apply {
                    duration = 300L
                    addUpdateListener {
                        if (it.animatedFraction > 0.5f) {
                            if (floatIconsVisible) {
                                binding.activityArticleFloatBtn.ivClose.visible()
                            } else {
                                binding.activityArticleFloatBtn.ivClose.invisible()
                            }
                        }
                    }
                },
            )
            floatIcons.forEachIndexed { index, (val container, val shadow) ->
                anims.add(
                    AnimatorSet().apply {
                        duration = 300L
                        val isBegin = container.translationY == 0f
                        playTogether(
                            ObjectAnimator.ofFloat(
                                container,
                                "translationY",
                                if (isBegin) 0f else container.translationY,
                                if (floatIconsVisible) -container.height.toFloat() * (index + 1) else 0f,
                            ),
                            ObjectAnimator.ofFloat(
                                shadow,
                                "alpha",
                                if (isBegin) 0f else shadow.alpha,
                                if (floatIconsVisible) 1f else 0f,
                            ),
                        )
                    },
                )
            }
            playTogether(anims)
            interpolator = DecelerateInterpolator()
            addListener(object : Animator.AnimatorListener {
                override fun onAnimationStart(animation: Animator) {
                    floatIcons.forEach { it.container.visible() }
                }

                override fun onAnimationRepeat(animation: Animator) = Unit

                override fun onAnimationEnd(animation: Animator) {
                    floatIcons.forEach {
                        if (it.container.translationY == 0f) it.container.invisible()
                    }
                }

                override fun onAnimationCancel(animation: Animator) = Unit
            })
        }
        floatIconsAnim?.start()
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
        ): Intent = Intent(context, ReaderActivity::class.java).apply {
            putExtra(EXTRA_URL, url)
            if (!title.isNullOrBlank()) putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_ARTICLE_ID, articleId)
            putExtra(EXTRA_COLLECTED, isCollected)
        }
    }
}
