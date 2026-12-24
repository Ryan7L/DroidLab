package per.goweii.wanandroid.feature.main.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import androidx.activity.viewModels
import androidx.core.net.toUri
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebPageHost
import com.crayon.web.browser.WebPageLifecycle
import com.crayon.web.browser.WebViewConfig
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.web.theme.Material3WebThemeSource
import per.goweii.wanandroid.ui.dialog.LoadingDialog
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.core.util.InputMethodUtils
import per.goweii.wanandroid.core.log.LogUtils
import per.goweii.wanandroid.core.util.listener.SimpleTextWatcher
import per.goweii.wanandroid.databinding.ActivityShareArticleBinding
import per.goweii.wanandroid.feature.main.viewmodel.ShareArticleUiEvent
import per.goweii.wanandroid.feature.main.viewmodel.ShareArticleViewModel
import per.goweii.wanandroid.core.router.UrlOpenUtils
import per.goweii.wanandroid.core.auth.UserUtils

/**
 * 分享文章到广场页（Kotlin + MVVM + `:web-core` [WebPageHost] 自动抓取链接标题）。
 */
class ShareArticleActivity :
    BaseBindingActivity<ActivityShareArticleBinding>(ActivityShareArticleBinding::inflate) {

    private val viewModel by viewModels<ShareArticleViewModel> {
        viewModelFactory { ShareArticleViewModel(appContainer.articleRepository) }
    }

    private var webPageHost: WebPageHost? = null
    private var loadingDialog: LoadingDialog? = null

    override fun applyInsets() {
        EdgeToEdgeUtils.applyContentInsets(binding.root, includeIme = true)
    }

    override fun initView(savedInstanceState: Bundle?) {
        binding.tvOpen.setOnClickListener {
            UrlOpenUtils.with(binding.etLink.text.toString())
                .title(binding.etTitle.text.toString())
                .open(this)
        }
        binding.tvRefresh.setOnClickListener {
            refreshTitle(binding.etLink.text.toString())
        }
        binding.tvShare.setOnClickListener {
            val title = binding.etTitle.text.toString()
            if (title.isEmpty()) {
                binding.etTitle.requestFocus()
                return@setOnClickListener
            }
            val link = binding.etLink.text.toString()
            if (link.isEmpty()) {
                binding.etLink.requestFocus()
                return@setOnClickListener
            }
            InputMethodUtils.hide(binding.etLink)
            viewModel.shareArticle(title, link)
        }

        val link = intent.getStringExtra("link").orEmpty()
        if (link.isNotEmpty()) {
            binding.etLink.setText(link)
        }
        val title = intent.getStringExtra("title").orEmpty()
        if (title.isEmpty()) {
            refreshTitle(link)
        } else {
            resetTitle(title)
        }
        binding.etLink.addTextChangedListener(object : SimpleTextWatcher() {
            override fun afterTextChanged(s: Editable) {
                refreshTitle(s.toString())
            }
        })
    }

    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            if (state.isSubmitting) {
                if (loadingDialog == null) {
                    loadingDialog = LoadingDialog.with(this)
                }
                loadingDialog?.show()
            } else {
                loadingDialog?.clear()
                loadingDialog = null
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                ShareArticleUiEvent.ShareSuccess -> finish()
                is ShareArticleUiEvent.ShareFailed -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun onDestroy() {
        loadingDialog?.clear()
        loadingDialog = null
        webPageHost?.release()
        webPageHost = null
        super.onDestroy()
    }

    private fun isCorrectUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { url.trim().toUri() }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return false
        return !uri.host.isNullOrBlank()
    }

    private fun refreshTitle(url: String?) {
        LogUtils.i(TAG, "refreshTitle=$url")
        webPageHost?.stopLoading()
        if (!isCorrectUrl(url)) {
            resetTitle("")
            return
        }
        val targetUrl = url!!.trim()
        val host = webPageHost ?: WebPageHost(
            activity = this,
            container = binding.wc,
            config = WebViewConfig.browser(),
            themeSource = Material3WebThemeSource(),
            navigationPolicy = WebNavigationPolicy.HTTP_ONLY,
            pageLifecycle = object : WebPageLifecycle {
                override fun onTitleChanged(title: String) {
                    if (title.isNotBlank()) {
                        resetTitle(title)
                    }
                }
            },
        ).also {
            it.attachTo(this)
            webPageHost = it
        }
        host.loadUrl(targetUrl)
    }

    private fun resetTitle(title: String) {
        if (isFinishing || isDestroyed) return
        if (binding.etTitle.text.toString() == title) return
        binding.etTitle.setText(title)
        binding.etTitle.setSelection(title.length)
    }

    companion object {
        private val TAG = ShareArticleActivity::class.java.simpleName

        @JvmStatic
        fun start(context: Context) {
            start(context, "", "")
        }

        @JvmStatic
        fun start(context: Context, link: String) {
            start(context, "", link)
        }

        @JvmStatic
        fun start(context: Context, title: String, link: String) {
            if (!UserUtils.getInstance().doIfLogin(context)) return
            val intent = Intent(context, ShareArticleActivity::class.java).apply {
                putExtra("title", title)
                putExtra("link", link)
            }
            context.startActivity(intent)
        }
    }
}
