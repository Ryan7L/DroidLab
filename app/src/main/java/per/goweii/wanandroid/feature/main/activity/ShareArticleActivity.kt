package per.goweii.wanandroid.feature.main.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.net.toUri
import androidx.core.widget.doAfterTextChanged
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebPageHost
import com.crayon.web.browser.WebPageLifecycle
import com.crayon.web.browser.WebViewConfig
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.auth.LoginGate
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.hideSoftInput
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.core.web.theme.Material3WebThemeSource
import per.goweii.wanandroid.databinding.ActivityShareArticleBinding
import per.goweii.wanandroid.feature.main.viewmodel.ShareArticleUiEvent
import per.goweii.wanandroid.feature.main.viewmodel.ShareArticleViewModel
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.motion.bindInputMotion
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.ui.widget.MotionActionButton

/**
 * 分享文章到广场页（M3 视觉重构版：OutlinedBox 输入框 + 自动抓取网页标题 + 52dp Pill 发布按钮）。
 */
class ShareArticleActivity :
    BaseBindingActivity<ActivityShareArticleBinding>(ActivityShareArticleBinding::inflate) {
    
    private val viewModel by viewModels<ShareArticleViewModel> {
        viewModelFactory { ShareArticleViewModel(appContainer.articleRepository) }
    }
    
    private var webPageHost: WebPageHost? = null
    
    override fun applyInsets() {
        EdgeToEdgeUtils.applyContentInsets(binding.root, includeIme = true)
    }
    
    override fun initView(savedInstanceState: Bundle?) {
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.tvOpen.setOnClickListener {
            UrlOpener.with(binding.etLink.text?.toString().orEmpty())
                .title(binding.etTitle.text?.toString().orEmpty())
                .forceWeb()
                .open(this)
        }
        binding.tvRefresh.setOnClickListener {
            refreshTitle(binding.etLink.text?.toString())
        }
        val titleMotion = binding.tilTitle.bindInputMotion(this)
        val linkMotion = binding.tilLink.bindInputMotion(this)
        binding.tvShare.setOnClickListener {
            val title = binding.etTitle.text?.toString().orEmpty()
            if (title.isEmpty()) {
                binding.etTitle.requestFocus()
                binding.tilTitle.error = getString(R.string.share_title_required)
                titleMotion.invalid()
                return@setOnClickListener
            }
            val link = binding.etLink.text?.toString().orEmpty()
            if (link.isEmpty()) {
                binding.etLink.requestFocus()
                binding.tilLink.error = getString(R.string.please_enter_the_url)
                linkMotion.invalid()
                return@setOnClickListener
            }
            binding.etLink.hideSoftInput()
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
        val sharerName = appContainer.authManager.currentUser
            ?.let { it.nickname.ifBlank { it.publicName }.ifBlank { it.username } }
            ?.takeIf { it.isNotBlank() }
            ?: "DroidLab"
        binding.tvPreviewMeta.text = getString(R.string.share_preview_meta_fmt, sharerName)
        updatePreviewTitle(binding.etTitle.text?.toString().orEmpty())
        
        binding.etTitle.doAfterTextChanged { s ->
            val text = s?.toString().orEmpty()
            if (text.isNotEmpty()) binding.tilTitle.error = null
            updatePreviewTitle(text)
        }
        binding.etLink.doAfterTextChanged { s ->
            val text = s?.toString().orEmpty()
            if (text.isNotEmpty()) binding.tilLink.error = null
            refreshTitle(text)
        }
    }
    
    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            if (state.isSubmitting) {
                binding.tvShare.show(MotionActionButton.State.LOADING, getString(R.string.loading))
            } else if (binding.tvShare.actionState != MotionActionButton.State.SUCCESS) {
                binding.tvShare.show(MotionActionButton.State.IDLE)
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                ShareArticleUiEvent.ShareSuccess -> {
                    binding.tvShare.show(
                        MotionActionButton.State.SUCCESS,
                        getString(R.string.complete)
                    )
                    finish()
                }
                
                is ShareArticleUiEvent.ShareFailed -> ToastMaker.showShort(event.message)
            }
        }
    }
    
    override fun onDestroy() {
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
        AppLogger.i("refreshTitle=$url", TAG)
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
        if (binding.etTitle.text?.toString() == title) return
        binding.etTitle.setText(title)
        binding.etTitle.setSelection(title.length)
        updatePreviewTitle(title)
    }
    
    private fun updatePreviewTitle(rawTitle: String) {
        val trimmed = rawTitle.trim()
        if (trimmed.isEmpty()) {
            binding.tvPreviewTitle.setText(R.string.share_preview_title_hint)
            binding.tvPreviewTitle.alpha = 0.55f
        } else {
            binding.tvPreviewTitle.text = trimmed
            binding.tvPreviewTitle.alpha = 1f
        }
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
            if (!LoginGate.requireLogin(context)) return
            val intent = Intent(context, ShareArticleActivity::class.java).apply {
                putExtra("title", title)
                putExtra("link", link)
            }
            context.startActivity(intent)
        }
    }
}
