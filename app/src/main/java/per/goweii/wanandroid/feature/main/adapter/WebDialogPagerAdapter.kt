package per.goweii.wanandroid.feature.main.adapter

import android.app.Activity
import android.util.SparseArray
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.viewpager.widget.PagerAdapter
import com.crayon.web.browser.WebNavigationDecision
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebPageHost
import com.crayon.web.browser.WebViewConfig
import com.crayon.web.util.ContentUtils
import per.goweii.wanandroid.R
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.core.web.policy.UrlIdentity
import per.goweii.wanandroid.core.web.policy.WanCookieBridge
import per.goweii.wanandroid.core.web.theme.Material3WebThemeSource
import per.goweii.wanandroid.ui.widget.WebContainer

/**
 * 首页长按文章快览 / 积分规则弹窗使用的分页 WebView 适配器（基于 `:web-core` [WebPageHost]）。
 */
class WebDialogPagerAdapter(
    private val activity: Activity,
    topArticles: List<ArticleModel>?,
    articles: List<ArticleModel>?,
) : PagerAdapter() {

    private val topItems: MutableList<ArticleModel>? = topArticles?.toMutableList()
    private val items: MutableList<ArticleModel>? = articles?.toMutableList()
    private val webs = SparseArray<WebPageHost>()
    private val themeSource = Material3WebThemeSource()
    private var onDoubleClickListener: OnDoubleClickListener? = null

    fun setOnDoubleClickListener(listener: OnDoubleClickListener?) {
        onDoubleClickListener = listener
    }

    fun getWebHost(pos: Int): WebPageHost? = webs.get(pos)

    fun resumeAndPauseOthersAgentWeb(pos: Int) {
        for (i in 0 until webs.size()) {
            val index = webs.keyAt(i)
            val web = webs.valueAt(i) ?: continue
            if (index == pos) {
                web.resume()
            } else {
                web.pause()
            }
        }
    }

    fun pauseAllWeb() {
        for (i in 0 until webs.size()) {
            webs.valueAt(i)?.pause()
        }
    }

    fun destroyAllWeb() {
        for (i in 0 until webs.size()) {
            webs.valueAt(i)?.release()
        }
        webs.clear()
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

    override fun getCount(): Int = (topItems?.size ?: 0) + (items?.size ?: 0)

    override fun instantiateItem(container: ViewGroup, position: Int): Any {
        val article = getArticle(position)
        val rootView = LayoutInflater.from(container.context)
            .inflate(R.layout.dialog_web_vp_item, container, false)
        val wc = rootView.findViewById<WebContainer>(R.id.dialog_web_wc)
        wc.setOnDoubleClickListener { _, _ ->
            getArticle(position)?.let { latest ->
                onDoubleClickListener?.onDoubleClick(position, latest)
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
        if (initialUrl.isNotEmpty()) {
            host.loadUrl(initialUrl)
        }
        webs.put(position, host)
        container.addView(rootView)
        return rootView
    }

    override fun destroyItem(container: ViewGroup, position: Int, obj: Any) {
        webs.get(position)?.release()
        webs.remove(position)
        (obj as? View)?.let { container.removeView(it) }
    }

    override fun isViewFromObject(view: View, obj: Any): Boolean = view === obj

    fun interface OnDoubleClickListener {
        fun onDoubleClick(pos: Int, data: ArticleModel)
    }
}
