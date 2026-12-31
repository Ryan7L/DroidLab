package per.goweii.wanandroid.feature.main.adapter

import android.app.Activity
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.crayon.web.browser.WebNavigationDecision
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebPageHost
import com.crayon.web.browser.WebPageLifecycle
import com.crayon.web.browser.WebViewConfig
import com.crayon.web.util.ContentUtils
import per.goweii.wanandroid.core.ext.openBrowser
import per.goweii.wanandroid.core.web.policy.UrlIdentity
import per.goweii.wanandroid.core.web.policy.WanCookieBridge
import per.goweii.wanandroid.core.web.theme.Material3WebThemeSource
import per.goweii.wanandroid.databinding.DialogWebVpItemBinding
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.feature.web.WebErrorViewBinder
import per.goweii.wanandroid.feature.web.renderWebProgress

/**
 * 首页长按文章快览 / 积分规则弹窗使用的分页 WebView 适配器（对齐 m3_webdialog：域名胶囊 + 全屏阅读 + 2dp 进度条 + M3 404 状态）。
 */
class WebDialogPagerAdapter(
    private val activity: Activity,
    topArticles: List<ArticleModel>?,
    articles: List<ArticleModel>?,
    private val onOpenFullscreen: (ArticleModel) -> Unit,
) : RecyclerView.Adapter<WebDialogPagerAdapter.WebViewHolder>() {
    
    private val topItems: MutableList<ArticleModel>? = topArticles?.toMutableList()
    private val items: MutableList<ArticleModel>? = articles?.toMutableList()
    private val activeHosts = linkedSetOf<WebPageHost>()
    private var webPaused = true
    private val themeSource = Material3WebThemeSource()
    private var onDoubleClickListener: OnDoubleClickListener? = null
    
    fun setOnDoubleClickListener(listener: OnDoubleClickListener?) {
        onDoubleClickListener = listener
    }
    
    fun resumeAllWeb() {
        webPaused = false
        activeHosts.forEach { it.resume() }
    }
    
    fun pauseAllWeb() {
        webPaused = true
        activeHosts.forEach { it.pause() }
    }
    
    fun destroyAllWeb() {
        activeHosts.toList().forEach { it.release() }
        activeHosts.clear()
    }
    
    fun getArticle(pos: Int): ArticleModel? {
        val topCount = topItems?.size ?: 0
        if (pos < topCount) {
            return topItems?.getOrNull(pos)
        }
        return items?.getOrNull(pos - topCount)
    }
    
    fun updateCollect(pos: Int, collected: Boolean) {
        val topCount = topItems?.size ?: 0
        if (pos < topCount) {
            val current = topItems?.getOrNull(pos) ?: return
            topItems[pos] = current.copy(isCollect = collected)
        } else {
            val idx = pos - topCount
            val current = items?.getOrNull(idx) ?: return
            items[idx] = current.copy(isCollect = collected)
        }
    }
    
    override fun getItemCount(): Int = (topItems?.size ?: 0) + (items?.size ?: 0)
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WebViewHolder {
        val binding = DialogWebVpItemBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return WebViewHolder(binding)
    }
    
    override fun onBindViewHolder(holder: WebViewHolder, position: Int) {
        holder.releaseHost()
        val article = getArticle(position)
        val itemBinding = holder.binding
        val initialUrl = article?.url.orEmpty().trim()
        val hostText =
            runCatching { initialUrl.toUri().host }.getOrNull().orEmpty().ifBlank { initialUrl }
        
        itemBinding.tvHostPill.text = hostText
        itemBinding.llHostPill.isVisible = hostText.isNotBlank()
        itemBinding.btnFullscreenRead.isVisible =
            article != null && ContentUtils.isHttpOrHttps(initialUrl)
        itemBinding.btnFullscreenRead.setOnClickListener {
            val adapterPos = holder.bindingAdapterPosition
            val target =
                if (adapterPos != RecyclerView.NO_POSITION) getArticle(adapterPos) else article
            if (target != null) {
                onOpenFullscreen(target)
            }
        }
        
        WebErrorViewBinder.hide(itemBinding.webErrorView)
        itemBinding.pbWebProgress.animate().cancel()
        itemBinding.pbWebProgress.alpha = 1f
        itemBinding.pbWebProgress.isVisible = false
        
        itemBinding.dialogWebWc.setOnDoubleClickListener { _, _ ->
            val adapterPos = holder.bindingAdapterPosition
            if (adapterPos != RecyclerView.NO_POSITION) {
                getArticle(adapterPos)?.let { latest ->
                    onDoubleClickListener?.onDoubleClick(adapterPos, latest)
                }
            }
        }
        
        var initialAllowed = false
        val previewPolicy = WebNavigationPolicy { request ->
            if (!request.isForMainFrame || !ContentUtils.isHttpOrHttps(request.url)) {
                return@WebNavigationPolicy WebNavigationDecision.BLOCK
            }
            if (!initialAllowed) {
                initialAllowed = true
                return@WebNavigationPolicy WebNavigationDecision.ALLOW
            }
            if (request.isRedirect && initialUrl.isNotEmpty() && UrlIdentity.isSameLogicalUrl(
                    request.url,
                    initialUrl
                )
            ) {
                WebNavigationDecision.ALLOW
            } else {
                WebNavigationDecision.BLOCK
            }
        }
        
        val host = WebPageHost(
            activity = activity,
            container = itemBinding.dialogWebWc,
            config = WebViewConfig.browser(),
            themeSource = themeSource,
            navigationPolicy = previewPolicy,
            requestInterceptors = listOf(WanCookieBridge.SyncInterceptor()),
            pageLifecycle = object : WebPageLifecycle {
                override fun onPageStarted(url: String) {
                    WebErrorViewBinder.hide(itemBinding.webErrorView)
                    itemBinding.pbWebProgress.renderWebProgress(true, 5)
                }
                
                override fun onProgressChanged(progress: Int) {
                    itemBinding.pbWebProgress.renderWebProgress(progress in 1..99, progress)
                }
                
                override fun onPageFinished(url: String) {
                    itemBinding.pbWebProgress.renderWebProgress(false, 100)
                    val resolvedHost = runCatching { url.toUri().host }.getOrNull().orEmpty()
                    if (resolvedHost.isNotBlank()) {
                        itemBinding.tvHostPill.text = resolvedHost
                    }
                }
                
                override fun onPageError(errorCode: Int, description: String, url: String) {
                    itemBinding.pbWebProgress.renderWebProgress(false, 100)
                    showCardError(holder, null, description, url.ifBlank { initialUrl })
                }
                
                override fun onHttpError(statusCode: Int, reasonPhrase: String, url: String) {
                    itemBinding.pbWebProgress.renderWebProgress(false, 100)
                    showCardError(holder, statusCode, reasonPhrase, url.ifBlank { initialUrl })
                }
            },
        )
        holder.host = host
        activeHosts.add(host)
        if (initialUrl.isNotEmpty()) {
            host.loadUrl(initialUrl)
        }
        // ViewPager2 可能在弹窗尚未恢复或已退到后台时绑定页面。
        if (webPaused) host.pause()
    }
    
    private fun showCardError(
        holder: WebViewHolder,
        statusCode: Int?,
        description: String,
        url: String,
    ) {
        WebErrorViewBinder.show(
            binding = holder.binding.webErrorView,
            statusCode = statusCode,
            description = description,
            url = url,
            onRetry = {
                WebErrorViewBinder.hide(holder.binding.webErrorView)
                holder.host?.reload()
            },
            onOpenBrowser = { targetUrl ->
                if (ContentUtils.isHttpOrHttps(targetUrl)) {
                    activity.openBrowser(targetUrl)
                }
            },
        )
    }
    
    override fun onViewRecycled(holder: WebViewHolder) {
        holder.releaseHost()
        super.onViewRecycled(holder)
    }
    
    inner class WebViewHolder(val binding: DialogWebVpItemBinding) :
        RecyclerView.ViewHolder(binding.root) {
        var host: WebPageHost? = null
        
        fun releaseHost() {
            binding.pbWebProgress.animate().cancel()
            WebErrorViewBinder.hide(binding.webErrorView)
            host?.let {
                activeHosts.remove(it)
                it.release()
            }
            host = null
        }
    }
    
    fun interface OnDoubleClickListener {
        fun onDoubleClick(pos: Int, data: ArticleModel)
    }
}
