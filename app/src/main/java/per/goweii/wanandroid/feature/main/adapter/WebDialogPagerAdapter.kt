package per.goweii.wanandroid.feature.main.adapter

import android.app.Activity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.crayon.web.browser.WebNavigationDecision
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebPageHost
import com.crayon.web.browser.WebViewConfig
import com.crayon.web.util.ContentUtils
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.web.policy.UrlIdentity
import per.goweii.wanandroid.core.web.policy.WanCookieBridge
import per.goweii.wanandroid.core.web.theme.Material3WebThemeSource
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.ui.widget.WebContainer

/**
 * 首页长按文章快览 / 积分规则弹窗使用的分页 WebView 适配器（基于 [androidx.viewpager2.widget.ViewPager2] + `:web-core` [WebPageHost]）。
 */
class WebDialogPagerAdapter(
    private val activity: Activity,
    topArticles: List<ArticleModel>?,
    articles: List<ArticleModel>?,
) : RecyclerView.Adapter<WebDialogPagerAdapter.WebViewHolder>() {

    private val topItems: MutableList<ArticleModel>? = topArticles?.toMutableList()
    private val items: MutableList<ArticleModel>? = articles?.toMutableList()
    private val activeHosts = linkedSetOf<WebPageHost>()
    private val themeSource = Material3WebThemeSource()
    private var onDoubleClickListener: OnDoubleClickListener? = null

    fun setOnDoubleClickListener(listener: OnDoubleClickListener?) {
        onDoubleClickListener = listener
    }

    fun pauseAllWeb() {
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
        val rootView = LayoutInflater.from(parent.context)
            .inflate(R.layout.dialog_web_vp_item, parent, false)
        return WebViewHolder(rootView)
    }

    override fun onBindViewHolder(holder: WebViewHolder, position: Int) {
        holder.releaseHost()
        val article = getArticle(position)
        val wc = holder.webContainer
        wc.setOnDoubleClickListener { _, _ ->
            val adapterPos = holder.bindingAdapterPosition
            if (adapterPos != RecyclerView.NO_POSITION) {
                getArticle(adapterPos)?.let { latest ->
                    onDoubleClickListener?.onDoubleClick(adapterPos, latest)
                }
            }
        }

        val initialUrl = article?.url.orEmpty().trim()
        var initialAllowed = false
        val previewPolicy = WebNavigationPolicy { request ->
            if (!request.isForMainFrame || !ContentUtils.isHttpOrHttps(request.url)) {
                return@WebNavigationPolicy WebNavigationDecision.BLOCK
            }
            if (!initialAllowed) {
                initialAllowed = true
                return@WebNavigationPolicy WebNavigationDecision.ALLOW
            }
            if (request.isRedirect && initialUrl.isNotEmpty() && UrlIdentity.isSameLogicalUrl(request.url, initialUrl)) {
                WebNavigationDecision.ALLOW
            } else {
                WebNavigationDecision.BLOCK
            }
        }

        val host = WebPageHost(
            activity = activity,
            container = wc,
            config = WebViewConfig.browser(),
            themeSource = themeSource,
            navigationPolicy = previewPolicy,
            requestInterceptors = listOf(WanCookieBridge.SyncInterceptor()),
        )
        holder.host = host
        activeHosts.add(host)
        if (initialUrl.isNotEmpty()) {
            host.loadUrl(initialUrl)
        }
    }

    override fun onViewRecycled(holder: WebViewHolder) {
        holder.releaseHost()
        super.onViewRecycled(holder)
    }

    inner class WebViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val webContainer: WebContainer = itemView.findViewById(R.id.dialog_web_wc)
        var host: WebPageHost? = null

        fun releaseHost() {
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
