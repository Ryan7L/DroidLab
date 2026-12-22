package per.goweii.refactory.web.wan.policy

import android.net.Uri
import androidx.core.net.toUri
import com.crayon.web.browser.WebAssetHost
import com.crayon.web.browser.WebNavigationDecision
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebNavigationRequest
import com.crayon.web.util.ContentUtils

/**
 * R01 阅读页导航策略：本地阅读文档/锚点放行，其余链接禁止在阅读器 WebView 内直接跳转并回调 [onLinkRequested]。
 */
class ReaderNavigationPolicy(
    private val onLinkRequested: (String) -> Unit,
) : WebNavigationPolicy {

    override fun onNavigation(request: WebNavigationRequest): WebNavigationDecision {
        val uri = request.url.toUri()
        if (isLocalReaderPage(uri)) return WebNavigationDecision.ALLOW
        val scheme = uri.scheme?.lowercase()
        if (ContentUtils.isHttpOrHttps(request.url) || scheme in EXTERNAL_SCHEMES) {
            onLinkRequested(request.url)
        }
        // 阅读器 WebView 只承载本地模板，任何外部链接均在 WebView 层阻断并转交宿主打开。
        return WebNavigationDecision.BLOCK
    }

    /** 仅放行通过 [WebAssetHost] 映射的本地阅读器资产路径（含页内目录锚点跳转）。 */
    private fun isLocalReaderPage(uri: Uri): Boolean =
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals(WebAssetHost.HOST, ignoreCase = true) &&
            uri.path.orEmpty().startsWith("/assets/reader/")

    private companion object {
        val EXTERNAL_SCHEMES = setOf("mailto", "tel", "sms", "geo", "market")
    }
}
