package per.goweii.wanandroid.feature.web

import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.net.toUri
import androidx.core.view.isVisible
import com.crayon.web.browser.WebDownloadRequest
import com.crayon.web.browser.WebNavigationDecision
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebPageHost
import com.crayon.web.browser.WebPageLifecycle
import com.crayon.web.browser.WebViewConfig
import com.crayon.web.util.ContentUtils
import org.json.JSONArray
import org.json.JSONObject
import per.goweii.anylayer.Layer
import per.goweii.refactory.base.BaseBindingActivity
import per.goweii.refactory.di.appContainer
import per.goweii.refactory.ext.collectWhenStarted
import per.goweii.refactory.web.policy.UrlIdentity
import per.goweii.refactory.web.policy.WanCookieBridge
import per.goweii.refactory.web.policy.WanNavigationPolicy
import per.goweii.refactory.web.theme.Material3WebThemeSource
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.wanandroid.BuildConfig
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.tts.TtsManager
import per.goweii.wanandroid.core.tts.TtsSource
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.CopyUtils
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.core.util.InputMethodUtils
import per.goweii.wanandroid.core.util.IntentUtils
import per.goweii.wanandroid.core.util.listener.OnClickListener2
import per.goweii.wanandroid.databinding.ActivityWebBinding
import per.goweii.wanandroid.feature.main.activity.ShareArticleActivity
import per.goweii.wanandroid.feature.main.dialog.ArticleShareDialog
import per.goweii.wanandroid.feature.main.dialog.WebGuideDialog
import per.goweii.wanandroid.feature.main.dialog.WebMenuDialog
import per.goweii.wanandroid.feature.main.dialog.WebQuickDialog
import per.goweii.wanandroid.feature.reader.ReaderActivity
import per.goweii.wanandroid.utils.GuideSPUtils
import per.goweii.wanandroid.utils.UserUtils
import per.goweii.wanandroid.widget.CollectView
import java.net.URLEncoder

/**
 * 原网页浏览页：
 * - 完整保留老版 DroidLab UI 外壳（[ActivityWebBinding] + 顶部地址/收藏栏 + 底部三键与菜单弹窗）；
 * - 业务状态收敛至 [WebViewModel]（按 URL 响应式订阅共享收藏仓库与 Room 稍后读流，消除异步竞态）；
 * - 底层 WebView 引擎使用 `:web-core` [WebPageHost] + [WanNavigationPolicy] + [WanCookieBridge]。
 */
class WebActivity :
    BaseBindingActivity<ActivityWebBinding>(ActivityWebBinding::inflate),
    SwipeBackAbility.OnlyEdge,
    SwipeBackAbility.ForceEdge {

    override val enableEdgeToEdgeByDefault: Boolean = false
    override val applyDefaultBottomSystemBarInset: Boolean = false

    private val viewModel: WebViewModel by viewModels {
        WebViewModel.factory(appContainer.articleActionDelegate)
    }

    private lateinit var pageHost: WebPageHost
    private lateinit var etTitle: EditText
    private lateinit var ivReader: ImageView
    private lateinit var ivInto: ImageView
    private lateinit var cvCollect: CollectView

    private var initialUrl: String = ""
    private var openedFromReader: Boolean = false
    private var scrollTopAnimator: ObjectAnimator? = null
    private var webQuickDialog: WebQuickDialog? = null
    private var webGuideDialog: WebGuideDialog? = null

    override fun swipeBackOnlyEdge(): Boolean = true
    override fun swipeBackForceEdge(): Boolean = true

    override fun applyInsets() {
        EdgeToEdgeUtils.applyBottomSystemBarInset(binding.flBottomBar)
    }

    override fun initView(savedInstanceState: Bundle?) {
        etTitle = binding.ab.getView(R.id.et_title)
        ivReader = binding.ab.getView(R.id.iv_reader)
        ivInto = binding.ab.getView(R.id.iv_into)
        cvCollect = binding.ab.getView(R.id.cv_collect)

        parseIntentAndInitViewModel()
        setupPageHost()
        setupControls()
        setupBackHandling()
    }

    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            setTopLoadingVisible(state.isLoading)
            if (cvCollect.isChecked != state.collected) {
                cvCollect.setChecked(state.collected, false)
            }
            binding.ivBack.setImageResource(if (state.canGoBack) R.drawable.ic_back else R.drawable.ic_close)
            switchIconEnable(binding.ivForward, state.canGoForward)
            if (!etTitle.hasFocus()) {
                val displayText = state.currentTitle.ifBlank { state.currentUrl }
                if (etTitle.text?.toString() != displayText) {
                    etTitle.setText(displayText)
                }
                etTitle.tag = state.currentUrl
            }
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
        if (initialUrl.isBlank()) {
            ToastMaker.showShort(getString(R.string.web_invalid_url))
            return
        }
        pageHost.loadUrl(initialUrl)
    }

    override fun onDestroy() {
        scrollTopAnimator?.cancel()
        scrollTopAnimator = null
        dismissQuickDialog()
        webGuideDialog?.dismiss()
        webGuideDialog = null
        super.onDestroy()
    }

    private fun parseIntentAndInitViewModel() {
        openedFromReader = intent.getBooleanExtra(EXTRA_FROM_READER, false)
        val routedUri = Router.getUriFrom(intent)
        val initialArticleId: Int
        val initialCollectId: Int
        val initialTitle: String
        if (routedUri != null) {
            initialUrl = routedUri.toString()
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
        )
        cvCollect.setChecked(initialCollected, false)
    }

    private fun setupPageHost() {
        val basePolicy = WanNavigationPolicy()
        val trackedPolicy = WebNavigationPolicy { request ->
            val decision = basePolicy.onNavigation(request)
            if (decision == WebNavigationDecision.ALLOW && request.isForMainFrame && request.hasGesture) {
                viewModel.onUserNavigationRequested(NavigationSource.USER_LINK)
            }
            decision
        }
        pageHost = WebPageHost(
            activity = this,
            container = binding.wc,
            config = WebViewConfig.browser(),
            themeSource = Material3WebThemeSource(),
            navigationPolicy = trackedPolicy,
            requestInterceptors = listOf(WanCookieBridge.SyncInterceptor()),
            pageLifecycle = pageLifecycle,
        )
        pageHost.attachTo(this)
    }

    private val pageLifecycle = object : WebPageLifecycle {
        override fun onPageStarted(url: String) {
            etTitle.clearFocus()
            viewModel.onPageStarted(url)
        }

        override fun onPageFinished(url: String) {
            val resolvedUrl = pageHost.webView?.url?.takeIf { it.isNotBlank() } ?: url
            val resolvedTitle = pageHost.webView?.title?.takeIf { it.isNotBlank() }
            viewModel.onPageFinished(resolvedUrl, resolvedTitle)
            showWebGuideDialogIfNeeded()
            scrollToKeywordsIfPresent(resolvedUrl)
        }

        override fun onProgressChanged(progress: Int) {
            viewModel.onProgressChanged(progress)
        }

        override fun onPageError(errorCode: Int, description: String, url: String) {
            viewModel.onLoadInterrupted()
            if (description.isNotBlank()) {
                ToastMaker.showShort(description)
            }
        }

        override fun onNavigationBlocked(url: String) {
            viewModel.onNavigationBlocked(url)
            if (!etTitle.hasFocus()) {
                updateAddressBarText(hasFocus = false)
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
    }

    private fun setupControls() {
        switchIconEnable(binding.ivForward, false)

        binding.ivMenu.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                showMenuDialog()
            }
        })
        binding.ivBack.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                viewModel.onUserNavigationRequested(NavigationSource.HISTORY)
                if (!pageHost.handleBackPressed()) {
                    finish()
                }
            }
        })
        binding.ivForward.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                viewModel.onUserNavigationRequested(NavigationSource.HISTORY)
                pageHost.goForward()
            }
        })
        binding.wc.setOnTouchDownListener {
            scrollTopAnimator?.cancel()
            etTitle.clearFocus()
        }
        binding.wc.setOnDoubleClickListener { _, _ ->
            if (UserUtils.getInstance().doIfLogin(this)) {
                viewModel.collectCurrentPage()
            }
        }
        ivReader.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                openReaderMode()
            }
        })
        ivInto.setOnClickListener { loadFromAddressBar() }
        etTitle.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                loadFromAddressBar()
                true
            } else {
                false
            }
        }
        etTitle.setOnFocusChangeListener { _, hasFocus ->
            ivReader.isVisible = !hasFocus
            ivInto.isVisible = hasFocus
            updateAddressBarText(hasFocus)
            if (hasFocus) {
                InputMethodUtils.show(etTitle)
                showQuickDialog()
            } else {
                InputMethodUtils.hide(etTitle)
                dismissQuickDialog()
            }
        }
        cvCollect.setOnClickListener(CollectView.OnClickListener { view ->
            if (!UserUtils.getInstance().doIfLogin(this)) {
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
        val raw = etTitle.text?.toString()?.trim().orEmpty()
        if (raw.isBlank()) return
        val normalized = if (raw.contains("://")) raw else "https://$raw"
        val uri = normalized.toUri()
        if (ContentUtils.isHttpOrHttps(normalized) && !uri.host.isNullOrBlank()) {
            viewModel.onAddressSubmitted(normalized)
            pageHost.loadUrl(normalized)
        } else {
            ToastMaker.showShort(getString(R.string.web_invalid_url))
        }
        etTitle.clearFocus()
    }

    private fun activeUrl(): String =
        pageHost.webView?.url?.takeIf { it.isNotBlank() }
            ?: viewModel.uiState.value.currentUrl.ifBlank { initialUrl }

    private fun activeTitle(): String =
        pageHost.webView?.title?.takeIf { it.isNotBlank() }
            ?: viewModel.uiState.value.currentTitle.ifBlank { activeUrl() }

    private fun setTopLoadingVisible(visible: Boolean) {
        binding.ab.foregroundLayer?.isVisible = visible
    }

    private fun updateAddressBarText(hasFocus: Boolean) {
        val url = activeUrl()
        val title = activeTitle()
        etTitle.tag = url
        etTitle.setText(if (hasFocus) url else title.ifBlank { url })
    }

    private fun switchIconEnable(view: View, enable: Boolean) {
        view.isEnabled = enable
        view.alpha = if (enable) 1.0f else 0.382f
    }

    private fun showQuickDialog() {
        if (webQuickDialog == null) {
            webQuickDialog = WebQuickDialog(
                binding.ab,
                object : WebQuickDialog.OnQuickClickListener {
                    override fun onCopyLink() {
                        CopyUtils.copyText(activeUrl())
                        ToastMaker.showShort(getString(R.string.copied))
                    }

                    override fun onBrowser() {
                        openExternally(activeUrl())
                    }

                    override fun onWanPwd() {
                        val encoded = URLEncoder.encode(activeUrl(), Charsets.UTF_8.name())
                        val content = getString(R.string.your_friend_shared_a_link_with_you)
                        val key = String.format(BuildConfig.WANPWD_FORMAT, BuildConfig.WANPWD_TYPE_WEB, encoded)
                        CopyUtils.copyText(String.format(content, key))
                        ToastMaker.showShort(getString(R.string.copied))
                    }
                },
            ).apply {
                addOnDismissListener(object : Layer.OnDismissListener {
                    override fun onPreDismiss(layer: Layer) = Unit
                    override fun onPostDismiss(layer: Layer) {
                        etTitle.clearFocus()
                    }
                })
            }
        }
        webQuickDialog?.show()
    }

    private fun dismissQuickDialog() {
        webQuickDialog?.dismiss()
    }

    private fun showWebGuideDialogIfNeeded() {
        if (GuideSPUtils.getInstance().isWebGuideShown || webGuideDialog != null) return
        webGuideDialog = WebGuideDialog(this).apply {
            addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
                override fun onShow(layer: Layer) = Unit
                override fun onDismiss(layer: Layer) {
                    GuideSPUtils.getInstance().setWebGuideShown()
                    webGuideDialog = null
                }
            })
        }
        webGuideDialog?.show()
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
                    if (UserUtils.getInstance().doIfLogin(this@WebActivity)) {
                        viewModel.toggleCollectCurrentPage()
                    }
                }

                override fun onReadLater() {
                    viewModel.toggleReadLaterCurrentPage()
                }

                override fun onHome() {
                    goHomePage()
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
                            ArticleShareDialog(this@WebActivity, covers, title, desc, url).show()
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

    private fun openReaderMode() {
        val url = activeUrl()
        if (!ContentUtils.isHttpOrHttps(url)) {
            ToastMaker.showShort(getString(R.string.reader_invalid_url))
            return
        }
        // 从阅读页切到原网页且仍停留在同一篇文章时，直接返回原阅读页，避免 Activity 反复叠栈。
        if (openedFromReader && initialUrl.isNotBlank() && UrlIdentity.isSameLogicalUrl(url, initialUrl)) {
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

    private fun goHomePage() {
        val webView = pageHost.webView ?: return
        var step = 0
        while (webView.canGoBackOrForward(step - 1)) step--
        if (step < 0) {
            viewModel.onUserNavigationRequested(NavigationSource.HISTORY)
            webView.goBackOrForward(step)
            return
        }
        if (initialUrl.isNotBlank() && !UrlIdentity.isSameLogicalUrl(activeUrl(), initialUrl)) {
            viewModel.onUserNavigationRequested(NavigationSource.HISTORY)
            pageHost.loadUrl(initialUrl)
            return
        }
        smoothScrollToTop()
        ToastMaker.showShort(getString(R.string.web_already_home))
    }

    private fun smoothScrollToTop() {
        val webView = pageHost.webView ?: return
        scrollTopAnimator?.cancel()
        webView.evaluateJavascript(JS_SMOOTH_SCROLL_TOP) { raw ->
            if (isFinishing || isDestroyed) return@evaluateJavascript
            if (raw != "\"js\"" && webView.scrollY > 0) {
                val startY = webView.scrollY
                scrollTopAnimator = ObjectAnimator.ofInt(webView, "scrollY", startY, 0).apply {
                    duration = (startY / 3).coerceIn(260, 480).toLong()
                    interpolator = DecelerateInterpolator(2f)
                    start()
                }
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
            callback(url, covers, title, desc)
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
                val source = TtsSource(
                    url = resolvedUrl,
                    cover = covers.firstOrNull()?.takeIf { it.isNotBlank() },
                    title = title.takeIf { it.isNotBlank() },
                    html = html,
                )
                val ttsManager = TtsManager.getInstance(this)
                if (!ttsManager.isSpeaking) {
                    ttsManager.playSource(source)
                } else {
                    ttsManager.addSource(source)
                }
            }
        }
    }

    private fun scrollToKeywordsIfPresent(url: String) {
        val rawKeywords = runCatching { url.toUri().getQueryParameter("scrollToKeywords") }.getOrNull()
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
        IntentUtils.openBrowser(this, url)
    }

    companion object {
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
        private const val JS_SMOOTH_SCROLL_TOP =
            "(function(){function ease(t){return 1-Math.pow(1-t,3);}function animEl(el){var s=el.scrollTop||0;if(s<=0)return false;if('scrollBehavior' in document.documentElement.style&&typeof el.scrollTo==='function'){try{el.scrollTo({top:0,behavior:'smooth'});return true;}catch(e){}}var t0=performance.now(),dur=Math.min(480,Math.max(240,s*0.25)),stop=false;function cancel(){stop=true;}window.addEventListener('touchstart',cancel,{once:true,passive:true});window.addEventListener('wheel',cancel,{once:true,passive:true});requestAnimationFrame(function step(now){if(stop)return;var p=Math.min(1,(now-t0)/dur);el.scrollTop=Math.round(s*(1-ease(p)));if(p<1)requestAnimationFrame(step);});return true;}var winY=window.pageYOffset||document.documentElement.scrollTop||document.body.scrollTop||0;if(winY>0){if('scrollBehavior' in document.documentElement.style){try{window.scrollTo({top:0,behavior:'smooth'});return 'js';}catch(e){}}animEl(document.scrollingElement||document.documentElement);return 'js';}var nodes=document.querySelectorAll('*');for(var i=0;i<nodes.length;i++){var el=nodes[i];if(el.scrollTop>0&&el.scrollHeight>el.clientHeight+8){var st=getComputedStyle(el);if(st.overflowY==='auto'||st.overflowY==='scroll'){animEl(el);return 'js';}}}return 'none';})()"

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
