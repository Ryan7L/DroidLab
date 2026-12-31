package per.goweii.wanandroid.core.web.policy

import androidx.core.net.toUri
import com.crayon.web.browser.WebAssetHost
import com.crayon.web.browser.WebNavigationDecision
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebNavigationRequest
import per.goweii.wanandroid.app.Constant
import per.goweii.wanandroid.core.config.SettingStore

/**
 * 原网页导航策略：http/https 实时联动 [SettingStore] 与 [HostInterceptPolicy] 的域名拦截设置，
 * 内置文档资产（`https://appassets.androidplatform.net/assets/doc/...`）不受域名白/黑名单阻断，
 * 白名单外部 scheme 交由系统拉起，其余一律拦截。
 */
class WanNavigationPolicy : WebNavigationPolicy {
    
    override fun onNavigation(request: WebNavigationRequest): WebNavigationDecision {
        val uri = request.url.toUri()
        val scheme = uri.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            if (uri.host.equals(WebAssetHost.HOST, ignoreCase = true)) {
                return if (Constant.isLocalDocAssetUrl(request.url)) {
                    WebNavigationDecision.ALLOW
                } else {
                    WebNavigationDecision.BLOCK
                }
            }
            return if (shouldInterceptHost(uri.host)) {
                WebNavigationDecision.BLOCK
            } else {
                WebNavigationDecision.ALLOW
            }
        }
        // 拒绝 intent://、javascript:// 等高风险或未知自定义协议；
        // 即便命中外部白名单，也仅允许主框架用户手势触发，防止网页静默重定向强拉外部应用。
        return if (scheme in EXTERNAL_SCHEMES && request.isForMainFrame && request.hasGesture) {
            WebNavigationDecision.OPEN_EXTERNAL
        } else {
            WebNavigationDecision.BLOCK
        }
    }
    
    private fun shouldInterceptHost(host: String?): Boolean {
        SettingStore.getInstance()
        return HostInterceptPolicy.shouldIntercept(host)
    }
    
    private companion object {
        /** 允许交由系统外部应用处理的非 HTTP 协议白名单。 */
        val EXTERNAL_SCHEMES = setOf(
            "mailto",
            "tel",
            "sms",
            "geo",
            "market",
            "weixin",
            "alipays",
        )
    }
}
