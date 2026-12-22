package per.goweii.refactory.web.wan.policy

import androidx.core.net.toUri
import com.crayon.web.browser.WebNavigationDecision
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebNavigationRequest

/**
 * R03 原网页导航策略：http/https 交给域名拦截设置判断，白名单外部 scheme 交由系统拉起，其余一律拦截。
 */
class WanNavigationPolicy : WebNavigationPolicy {

    override fun onNavigation(request: WebNavigationRequest): WebNavigationDecision {
        val uri = request.url.toUri()
        val scheme = uri.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            return if (HostInterceptUtils.shouldIntercept(uri.host)) {
                WebNavigationDecision.BLOCK
            } else {
                WebNavigationDecision.ALLOW
            }
        }
        // 拒绝 intent://、javascript:// 等高风险或未知自定义协议，仅放行明确允许的外部拉起协议。
        return if (scheme in EXTERNAL_SCHEMES) {
            WebNavigationDecision.OPEN_EXTERNAL
        } else {
            WebNavigationDecision.BLOCK
        }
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
