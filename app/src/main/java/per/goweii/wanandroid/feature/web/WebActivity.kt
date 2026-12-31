package per.goweii.wanandroid.feature.web

import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.app.ActivityOptionsCompat
import androidx.core.net.toUri
import com.crayon.web.browser.WebAssetHost
import com.crayon.web.browser.WebDownloadRequest
import com.crayon.web.browser.WebNavigationDecision
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebPageHost
import com.crayon.web.browser.WebPageLifecycle
import com.crayon.web.browser.WebViewConfig
import com.crayon.web.reader.ReaderImageItem
import com.crayon.web.util.ContentUtils
import org.json.JSONArray
import org.json.JSONObject
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Constant
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.core.auth.LoginGate
import per.goweii.wanandroid.core.config.GuideStore
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.copyText
import per.goweii.wanandroid.core.ext.openBrowser
import per.goweii.wanandroid.core.ext.setOnDebouncedClickListener
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.tts.TtsPlaybackController
import per.goweii.wanandroid.core.tts.TtsSource
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.core.web.policy.UrlIdentity
import per.goweii.wanandroid.core.web.policy.WanCookieBridge
import per.goweii.wanandroid.core.web.policy.WanNavigationPolicy
import per.goweii.wanandroid.core.web.theme.Material3WebThemeSource
import per.goweii.wanandroid.databinding.ActivityWebBinding
import per.goweii.wanandroid.domain.passcode.PasscodeType
import per.goweii.wanandroid.feature.main.activity.ShareArticleActivity
import per.goweii.wanandroid.feature.main.dialog.ArticleShareDialog
import per.goweii.wanandroid.feature.main.dialog.WebGuideDialog
import per.goweii.wanandroid.feature.main.dialog.WebMenuDialog
import per.goweii.wanandroid.feature.reader.ReaderActivity
import per.goweii.wanandroid.feature.reader.preview.ImagePreviewActivity
import per.goweii.wanandroid.feature.web.delegate.WebAddressBarDelegate
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.ui.widget.CollectView

/**
 * 原网页浏览页（M3 浏览器外壳 + `:web-core` 引擎）：
 * - 顶栏提供返回、双行标题/域名、更多菜单、可编辑 HTTPS 地址胶囊及贴底加载进度条；
 * - 中部全宽无边框展示 WebView，底栏为贴底 5 键操作栏（后退 / 前进 / 收藏 / 复制玩口令 / 外部浏览器）；
 * - 业务状态收敛至 [WebViewModel]，底层 WebView 引擎使用 `:web-core` [WebPageHost]。
 */
class WebActivity :
    BaseBindingActivity<ActivityWebBinding>(ActivityWebBinding::inflate) {
    
    private val ttsPlayback = TtsPlaybackController(this)
    
    override val applyDefaultBottomSystemBarInset: Boolean = false
    
    private val viewModel: WebViewModel by viewModels {
        WebViewModel.factory(appContainer.articleActionDelegate)
    }
    
    private lateinit var pageHost: WebPageHost
    private lateinit var addressBar: WebAddressBarDelegate
    private lateinit var cvCollect: CollectView
    
    private var initialUrl: String = ""
    private var historyRestored = false
    private var openedFromReader: Boolean = false
    private val motion by lazy { UiMotion(this) }
    private var scrollTopAnimator: ObjectAnimator? = null
    private var webGuideDialog: WebGuideDialog? = null
    
    override fun applyInsets() {
        EdgeToEdgeUtils.applyContentInsets(binding.root, includeIme = true)
    }
    
    override fun initView(savedInstanceState: Bundle?) {
        addressBar = WebAddressBarDelegate(
            binding = binding,
            activeUrl = ::activeUrl,
            activeTitle = ::activeTitle,
            onSubmit = ::loadFromAddressBar,
        )
        cvCollect = binding.cvCollect
        
        val restoredPage = savedInstanceState?.getString(STATE_URL)?.let { url ->
            WebNavigationSnapshot(
                url,
                savedInstanceState.getString(STATE_TITLE).orEmpty(),
                savedInstanceState.getString(STATE_ALIAS),
                savedInstanceState.getBoolean(STATE_INITIAL_COMPLETED, false),
            )
        }
        parseIntentAndInitViewModel(restoredPage)
        setupPageHost()
        setupControls()
        setupBackHandling()
        val currentUrl = viewModel.uiState.value.currentUrl
        if (restoredPage?.url == currentUrl) {
            savedInstanceState.getBundle(STATE_HISTORY)?.let { history ->
                historyRestored = pageHost.restoreHistory(history, currentUrl)
            }
        }
    }
    
    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            renderLoadingProgress(state.isLoading, state.loadProgress)
            if (cvCollect.isChecked != state.collected) {
                cvCollect.setChecked(state.collected, false)
            }
            addressBar.renderHistory(state.canGoBack, state.canGoForward)
            addressBar.renderFromState(state.currentTitle, state.currentUrl)
            renderErrorState(state.errorState)
        }
        
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is WebUiEvent.ShowMessage -> {
                    ToastMaker.showShort(event.text)
                    cvCollect.setChecked(viewModel.uiState.value.collected, false)
                }
                
                is WebUiEvent.ShowMessageRes -> {
                    ToastMaker.showShort(getString(event.resId))
                }
            }
        }
    }
    
    override fun loadData() {
        if (historyRestored) return
        val url = viewModel.uiState.value.currentUrl.ifBlank { initialUrl }
        if (url.isBlank()) {
            ToastMaker.showShort(getString(R.string.web_invalid_url))
            return
        }
        pageHost.loadUrl(url, hasGesture = false)
    }
    
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val snapshot = viewModel.navigationSnapshot()
        outState.putString(STATE_URL, snapshot.url)
        outState.putString(STATE_TITLE, snapshot.title)
        outState.putString(STATE_ALIAS, snapshot.initialAlias)
        outState.putBoolean(STATE_INITIAL_COMPLETED, snapshot.initialNavigationCompleted)
        pageHost.saveHistory(snapshot.url)?.let { outState.putBundle(STATE_HISTORY, it) }
    }
    
    override fun onStop() {
        addressBar.settle()
        scrollTopAnimator?.cancel()
        super.onStop()
    }
    
    override fun onDestroy() {
        scrollTopAnimator?.cancel()
        scrollTopAnimator = null
        webGuideDialog?.dismissAllowingStateLoss()
        webGuideDialog = null
        super.onDestroy()
    }
    
    private fun parseIntentAndInitViewModel(restoredPage: WebNavigationSnapshot?) {
        openedFromReader = intent.getBooleanExtra(EXTRA_FROM_READER, false)
        val routedUri = Router.getUriFrom(intent)
        val initialArticleId: Int
        val initialCollectId: Int
        val initialTitle: String
        if (routedUri != null) {
            initialUrl = if (Router.SCHEME.equals(routedUri.scheme, ignoreCase = true)) {
                routedUri.getQueryParameter("url").orEmpty().trim()
            } else {
                routedUri.toString()
            }
            initialArticleId = -1
            initialCollectId = -1
            initialTitle = ""
        } else {
            initialArticleId = intent.getIntExtra(EXTRA_ARTICLE_ID, -1)
            initialCollectId = intent.getIntExtra(EXTRA_COLLECT_ID, -1)
            initialTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
            initialUrl = intent.getStringExtra(EXTRA_URL).orEmpty()
                .ifBlank { intent.getStringExtra(EXTRA_COMPAT_URL).orEmpty() }
                .trim()
        }
        val initialCollected = intent.getBooleanExtra(EXTRA_COLLECTED, false)
        viewModel.initialize(
            url = initialUrl,
            title = initialTitle,
            articleId = initialArticleId,
            collectId = initialCollectId,
            collected = initialCollected,
            restoredPage = restoredPage,
        )
        cvCollect.setChecked(viewModel.uiState.value.collected, false)
    }
    
    private fun setupPageHost() {
        val basePolicy = WanNavigationPolicy()
        val trackedPolicy = WebNavigationPolicy { request ->
            val decision = basePolicy.onNavigation(request)
            if (decision == WebNavigationDecision.ALLOW && request.isForMainFrame) {
                if (request.isRedirect) {
                    viewModel.onServerRedirect(request.url)
                } else if (request.hasGesture && viewModel.uiState.value.pendingUrl == null) {
                    viewModel.onUserNavigationRequested(NavigationSource.USER_LINK)
                }
            }
            decision
        }
        val localAssetHost = if (Constant.isLocalDocAssetUrl(initialUrl)) {
            WebAssetHost(this)
        } else {
            null
        }
        pageHost = WebPageHost(
            activity = this,
            container = binding.wc,
            config = WebViewConfig.browser(),
            themeSource = Material3WebThemeSource(),
            navigationPolicy = trackedPolicy,
            requestInterceptors = listOf(WanCookieBridge.SyncInterceptor()),
            assetHost = localAssetHost,
            pageLifecycle = pageLifecycle,
        )
        pageHost.attachTo(this)
    }
    
    private val pageLifecycle = object : WebPageLifecycle {
        override fun onPageStarted(url: String) {
            addressBar.editor.clearFocus()
            viewModel.onPageStarted(url)
        }
        
        override fun onPageFinished(url: String) {
            val webView = pageHost.webView ?: return
            if (!viewModel.onPageFinished(url, webView.title, webView.url)) return
            showWebGuideDialogIfNeeded()
            scrollToKeywordsIfPresent(viewModel.uiState.value.currentUrl)
        }
        
        override fun onProgressChanged(progress: Int) {
            viewModel.onProgressChanged(progress)
        }
        
        override fun onPageError(errorCode: Int, description: String, url: String) {
            viewModel.onPageLoadError(description, url)
        }
        
        override fun onHttpError(statusCode: Int, reasonPhrase: String, url: String) {
            viewModel.onHttpError(statusCode, reasonPhrase, url)
        }
        
        override fun onNavigationBlocked(url: String) {
            viewModel.onNavigationBlocked(url)
            if (!addressBar.editor.hasFocus()) {
                addressBar.updateAddressBarText()
            }
            ToastMaker.showShort(getString(R.string.web_navigation_blocked))
        }
        
        override fun onRendererRecovered() {
            ToastMaker.showShort(getString(R.string.web_renderer_restarted))
        }
        
        override fun onDownloadRequested(request: WebDownloadRequest) {
            openExternally(request.url)
        }
        
        override fun onHistoryChanged(canGoBack: Boolean, canGoForward: Boolean) {
            viewModel.onHistoryChanged(canGoBack, canGoForward)
        }
        
        override fun onTitleChanged(title: String) {
            viewModel.onTitleChanged(title)
        }
        
        override fun onWebViewReady(webView: WebView) {
            webView.setOnLongClickListener { view ->
                val hitResult =
                    (view as? WebView)?.hitTestResult ?: return@setOnLongClickListener false
                val isImage = hitResult.type == WebView.HitTestResult.IMAGE_TYPE ||
                        hitResult.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                val imageUrl = hitResult.extra?.trim().orEmpty()
                if (isImage && ContentUtils.isHttpOrHttps(imageUrl)) {
                    val intent = ImagePreviewActivity.createIntent(
                        context = this@WebActivity,
                        images = listOf(ReaderImageItem(url = imageUrl)),
                        initialIndex = 0,
                        articleTitle = activeTitle(),
                    )
                    val options = ActivityOptionsCompat.makeCustomAnimation(this@WebActivity, 0, 0)
                    startActivity(intent, options.toBundle())
                    true
                } else {
                    false
                }
            }
        }
        
        override fun onWebViewReleasing(webView: WebView) {
            scrollTopAnimator?.cancel()
            webView.setOnLongClickListener(null)
        }
    }
    
    private fun setupControls() {
        addressBar.renderHistory(canGoBack = false, canGoForward = false)
        
        binding.ivTopBack.setOnDebouncedClickListener {
            finish()
        }
        binding.ivMenu.setOnDebouncedClickListener {
            showMenuDialog()
        }
        binding.ivBack.setOnDebouncedClickListener {
            viewModel.onUserNavigationRequested(NavigationSource.HISTORY)
            pageHost.handleBackPressed()
        }
        binding.ivForward.setOnDebouncedClickListener {
            viewModel.onUserNavigationRequested(NavigationSource.HISTORY)
            pageHost.goForward()
        }
        binding.ivCopyPwd.setOnDebouncedClickListener {
            copyWanPasscode()
        }
        binding.ivBrowser.setOnDebouncedClickListener {
            openExternally(activeUrl())
        }
        binding.ivRefresh.setOnDebouncedClickListener {
            addressBar.animateRefreshSpin()
            viewModel.onUserNavigationRequested(NavigationSource.RELOAD)
            pageHost.reload()
        }
        binding.wc.setOnTouchDownListener {
            scrollTopAnimator?.cancel()
            addressBar.editor.clearFocus()
        }
        binding.wc.setOnDoubleClickListener { _, _ ->
            if (LoginGate.requireLogin(this)) {
                viewModel.collectCurrentPage()
            }
        }
        binding.ivInto.setOnClickListener { loadFromAddressBar() }
        addressBar.bindInputs()
        cvCollect.setOnClickListener(CollectView.OnClickListener { view ->
            if (!LoginGate.requireLogin(this)) {
                cvCollect.setChecked(viewModel.uiState.value.collected, false)
                return@OnClickListener
            }
            if (view.isChecked) {
                viewModel.collectCurrentPage()
            } else {
                viewModel.uncollectCurrentPage()
            }
        })
    }
    
    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (!::pageHost.isInitialized || !pageHost.handleBackPressed()) {
                        finish()
                    }
                }
            },
        )
    }
    
    private fun loadFromAddressBar() {
        val raw = addressBar.editor.text?.toString()?.trim().orEmpty()
        if (raw.isBlank()) return
        val normalized = if (raw.contains("://")) raw else "https://$raw"
        val uri = normalized.toUri()
        if (ContentUtils.isHttpOrHttps(normalized) && !uri.host.isNullOrBlank()) {
            viewModel.onAddressSubmitted(normalized)
            pageHost.loadUrl(normalized)
        } else {
            ToastMaker.showShort(getString(R.string.web_invalid_url))
        }
        addressBar.editor.clearFocus()
    }
    
    private fun activeUrl(): String =
        pageHost.webView?.url?.takeIf { it.isNotBlank() }
            ?: viewModel.uiState.value.currentUrl.ifBlank { initialUrl }
    
    private fun activeTitle(): String =
        pageHost.webView?.title?.takeIf { it.isNotBlank() }
            ?: viewModel.uiState.value.currentTitle.ifBlank { activeUrl() }
    
    private fun renderLoadingProgress(visible: Boolean, progress: Int) {
        binding.loadingBar.renderWebProgress(visible, progress)
    }
    
    private fun renderErrorState(error: WebPageErrorState?) {
        if (error == null) {
            WebErrorViewBinder.hide(binding.webErrorView)
            return
        }
        val targetUrl = error.url.ifBlank { activeUrl() }
        WebErrorViewBinder.show(
            binding = binding.webErrorView,
            statusCode = error.statusCode,
            description = error.description,
            url = targetUrl,
            onRetry = {
                viewModel.onUserNavigationRequested(NavigationSource.RELOAD)
                if (pageHost.webView?.url.isNullOrBlank() && targetUrl.isNotBlank()) {
                    pageHost.loadUrl(targetUrl)
                } else {
                    pageHost.reload()
                }
            },
            onOpenBrowser = ::openExternally,
        )
    }
    
    private fun showWebGuideDialogIfNeeded() {
        if (GuideStore.getInstance().isWebGuideShown || webGuideDialog != null) return
        webGuideDialog = WebGuideDialog.show(this) {
            GuideStore.getInstance().setWebGuideShown()
            webGuideDialog = null
        }
    }
    
    private fun showMenuDialog() {
        val state = viewModel.uiState.value
        WebMenuDialog.show(
            this,
            activeUrl(),
            state.collected,
            state.readLater,
            object : WebMenuDialog.OnMenuClickListener {
                override fun onShareArticle() {
                    ShareArticleActivity.start(this@WebActivity, activeTitle(), activeUrl())
                }
                
                override fun onCollect() {
                    if (LoginGate.requireLogin(this@WebActivity)) {
                        viewModel.toggleCollectCurrentPage()
                    }
                }
                
                override fun onReadLater() {
                    viewModel.toggleReadLaterCurrentPage()
                }
                
                override fun onCopyWanPwd() {
                    copyWanPasscode()
                }
                
                override fun onRefresh() {
                    viewModel.onUserNavigationRequested(NavigationSource.RELOAD)
                    pageHost.reload()
                }
                
                override fun onGoTop() {
                    smoothScrollToTop()
                }
                
                override fun onCloseActivity() {
                    finish()
                }
                
                override fun onShare() {
                    extractPageShareInfo { url, covers, title, desc ->
                        if (!isFinishing && !isDestroyed) {
                            ArticleShareDialog.show(this@WebActivity, covers, title, desc, url)
                        }
                    }
                }
                
                override fun onOpenInBrowser() {
                    openExternally(activeUrl())
                }
                
                override fun onListen() {
                    startListen()
                }
                
                override fun onReaderMode() {
                    openReaderMode()
                }
            },
        )
    }
    
    private fun copyWanPasscode() {
        val content = getString(R.string.your_friend_shared_a_link_with_you)
        val key = appContainer.passcodeParser.format(PasscodeType.WEB_LINK, activeUrl())
        copyText(String.format(content, key))
        ToastMaker.showShort(getString(R.string.copied))
    }
    
    private fun openReaderMode() {
        val url = activeUrl()
        if (!ContentUtils.isHttpOrHttps(url)) {
            ToastMaker.showShort(getString(R.string.reader_invalid_url))
            return
        }
        // 从阅读页切到原网页且仍停留在同一篇文章时，直接返回原阅读页，避免 Activity 反复叠栈。
        if (openedFromReader && initialUrl.isNotBlank() && UrlIdentity.isSameLogicalUrl(
                url,
                initialUrl
            )
        ) {
            finish()
            return
        }
        val identity = viewModel.resolveIdentity(url)
        ReaderActivity.start(
            context = this,
            url = url,
            title = activeTitle(),
            articleId = identity.articleId,
            collectId = identity.collectId,
            collected = viewModel.uiState.value.collected,
        )
    }
    
    private fun smoothScrollToTop() {
        val webView = pageHost.webView ?: return
        scrollTopAnimator?.cancel()
        if (webView.scrollY == 0) {
            // 内嵌滚动容器由网页持有，保留浏览器自身的手势中断。
            val behavior = if (motion.enabled) "smooth" else "instant"
            webView.evaluateJavascript(JS_SCROLL_CONTAINER.replace("__BEHAVIOR__", behavior), null)
        } else if (!motion.enabled) {
            webView.scrollTo(webView.scrollX, 0)
        } else {
            scrollTopAnimator = ObjectAnimator.ofInt(webView, "scrollY", webView.scrollY, 0).apply {
                duration = motion.medium
                interpolator = motion.standard
                start()
            }
        }
    }
    
    private fun extractPageShareInfo(
        callback: (url: String, covers: List<String>, title: String, desc: String) -> Unit,
    ) {
        val url = activeUrl()
        val fallbackTitle = activeTitle()
        val webView = pageHost.webView
        if (webView == null) {
            callback(url, emptyList(), fallbackTitle, "")
            return
        }
        webView.evaluateJavascript(JS_EXTRACT_SHARE_INFO) { raw ->
            val info = PageShareInfoParser.parse(raw, url, fallbackTitle)
            callback(info.url, info.covers, info.title, info.desc)
        }
    }
    
    private fun startListen() {
        val webView = pageHost.webView ?: return
        webView.evaluateJavascript(JS_EXTRACT_HTML) { raw ->
            if (isFinishing || isDestroyed) return@evaluateJavascript
            val html = runCatching { JSONArray("[$raw]").optString(0) }.getOrNull().orEmpty()
            if (html.isBlank()) return@evaluateJavascript
            extractPageShareInfo { resolvedUrl, covers, title, _ ->
                if (isFinishing || isDestroyed) return@extractPageShareInfo
                val identity = viewModel.resolveIdentity(resolvedUrl)
                val source = TtsSource(
                    url = resolvedUrl,
                    cover = covers.firstOrNull()?.takeIf { it.isNotBlank() },
                    title = title.takeIf { it.isNotBlank() },
                    html = html,
                    articleId = identity.articleId,
                    collectId = identity.collectId,
                    collected = viewModel.uiState.value.collected,
                )
                ttsPlayback.playOrQueue(source)
            }
        }
    }
    
    private fun scrollToKeywordsIfPresent(url: String) {
        val rawKeywords =
            runCatching { url.toUri().getQueryParameter("scrollToKeywords") }.getOrNull()
        if (rawKeywords.isNullOrBlank()) return
        val firstKeyword = rawKeywords.split(",").firstOrNull { it.isNotBlank() } ?: return
        val escaped = JSONObject.quote(firstKeyword)
        pageHost.webView?.evaluateJavascript(
            "(function(){try{window.find($escaped,false,false,true);}catch(e){}})();",
            null,
        )
    }
    
    private fun openExternally(url: String) {
        if (!ContentUtils.isHttpOrHttps(url)) return
        openBrowser(url)
    }
    
    companion object {
        private const val STATE_URL = "web.currentUrl"
        private const val STATE_TITLE = "web.currentTitle"
        private const val STATE_ALIAS = "web.initialAlias"
        private const val STATE_INITIAL_COMPLETED = "web.initialCompleted"
        private const val STATE_HISTORY = "web.history"
        
        private const val EXTRA_URL = "url"
        private const val EXTRA_COMPAT_URL = "extra_web_url"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_ARTICLE_ID = "articleId"
        private const val EXTRA_COLLECT_ID = "collectId"
        private const val EXTRA_COLLECTED = "collected"
        private const val EXTRA_FROM_READER = "from_reader"
        
        private const val JS_EXTRACT_HTML =
            "(function(){return document.documentElement?document.documentElement.outerHTML:'';})()"
        private const val JS_EXTRACT_SHARE_INFO =
            "(function(){var t=document.title||'';var d='';var m=document.querySelector('meta[name=description],meta[property=\"og:description\"]');if(m&&m.content)d=m.content;var cs=[];var imgs=document.images||[];for(var i=0;i<imgs.length&&cs.length<6;i++){var s=imgs[i].currentSrc||imgs[i].src;if(s&&s.indexOf('http')===0&&cs.indexOf(s)<0)cs.push(s);}return JSON.stringify({title:t,desc:d,covers:cs});})()"
        private const val JS_SCROLL_CONTAINER = """
            (function() {
                const nodes = document.querySelectorAll('*');
                for (const el of nodes) {
                    if (el.scrollTop <= 0 || el.scrollHeight <= el.clientHeight + 8) continue;
                    if (el !== document.scrollingElement && !/^(auto|scroll)$/.test(getComputedStyle(el).overflowY)) continue;
                    try { el.scrollTo({top: 0, behavior: '__BEHAVIOR__'}); }
                    catch (e) { el.scrollTop = 0; }
                    break;
                }
            })()
        """
        
        @JvmStatic
        fun start(
            context: Context,
            url: String,
            title: String = "",
            articleId: Int = -1,
            collectId: Int = -1,
            collected: Boolean = false,
            fromReader: Boolean = false,
        ) {
            val intent = Intent(context, WebActivity::class.java).apply {
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ARTICLE_ID, articleId)
                putExtra(EXTRA_COLLECT_ID, collectId)
                putExtra(EXTRA_COLLECTED, collected)
                putExtra(EXTRA_FROM_READER, fromReader)
            }
            context.startActivity(intent)
        }
        
        fun createIntent(
            context: Context,
            url: String,
            title: String = "",
            articleId: Int = -1,
            collectId: Int = -1,
            collected: Boolean = false,
        ): Intent = Intent(context, WebActivity::class.java).apply {
            putExtra(EXTRA_URL, url)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_ARTICLE_ID, articleId)
            putExtra(EXTRA_COLLECT_ID, collectId)
            putExtra(EXTRA_COLLECTED, collected)
        }
    }
}
