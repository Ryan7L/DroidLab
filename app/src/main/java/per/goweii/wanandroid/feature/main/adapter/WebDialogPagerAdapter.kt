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
import per.goweii.wanandroid.web.policy.UrlIdentity
import per.goweii.wanandroid.web.policy.WanCookieBridge
import per.goweii.wanandroid.web.theme.Material3WebThemeSource
import per.goweii.wanandroid.R
import per.goweii.wanandroid.feature.main.model.ArticleBean
import per.goweii.wanandroid.widget.WebContainer

/**
 * 首页长按文章快览 / 积分规则弹窗使用的分页 WebView 适配器（基于 `:web-core` [WebPageHost]）。
 */
class WebDialogPagerAdapter(
    private val activity: Activity,
    private val topUrls: List<ArticleBean>?,
    private val urls: List<ArticleBean>?,
) : PagerAdapter() {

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

    fun getArticleBean(pos: Int): ArticleBean? {
        val topCount = topUrls?.size ?: 0
        if (pos < topCount) {
            return topUrls?.getOrNull(pos)
        }
        return urls?.getOrNull(pos - topCount)
    }

    override fun getCount(): Int = (topUrls?.size ?: 0) + (urls?.size ?: 0)

    override fun instantiateItem(container: ViewGroup, position: Int): Any {
        val bean = getArticleBean(position)
        val rootView = LayoutInflater.from(container.context)
            .inflate(R.layout.dialog_web_vp_item, container, false)
        val wc = rootView.findViewById<WebContainer>(R.id.dialog_web_wc)
        wc.setOnDoubleClickListener { _, _ ->
            if (bean != null) {
                onDoubleClickListener?.onDoubleClick(bean)
            }
        }

        val initialUrl = bean?.link.orEmpty().trim()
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
        fun onDoubleClick(data: ArticleBean)
    }
}
