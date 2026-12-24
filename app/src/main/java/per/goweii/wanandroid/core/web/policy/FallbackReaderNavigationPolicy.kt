package per.goweii.wanandroid.core.web.policy

import com.crayon.web.browser.WebNavigationDecision
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebNavigationRequest

/**
 * 阅读模式降级为原网页时的导航策略：
 * - 始终遵守 [delegate] 的域名拦截与安全协议约束；
 * - 仅在首次加载完成前允许初始文章地址及服务端重定向；
 * - 首次加载完成后，任何指向其他逻辑文档的主框架跳转（含用户点击与页面脚本跳转）均交由
 *   [onOpenExternalPage] 在 `WebActivity` 中打开并返回 [WebNavigationDecision.HANDLED]，
 *   确保 `ReaderActivity` 始终绑定最初的文章身份。
 */
class FallbackReaderNavigationPolicy(
    initialUrl: String,
    private val delegate: WebNavigationPolicy = WanNavigationPolicy(),
    private val onOpenExternalPage: (String) -> Unit,
) : WebNavigationPolicy {

    @Volatile
    private var boundUrl: String = initialUrl.trim()

    @Volatile
    private var initialLoadCompleted: Boolean = false

    /** 仅在首次加载阶段同步初始重定向后的最终 URL；首次加载完成后锁定绑定身份。 */
    fun onInitialPageFinished(resolvedUrl: String) {
        if (!initialLoadCompleted && resolvedUrl.isNotBlank()) {
            boundUrl = resolvedUrl.trim()
            initialLoadCompleted = true
        }
    }

    fun isBoundDocument(url: String): Boolean = UrlIdentity.isSameLogicalUrl(url, boundUrl)

    override fun onNavigation(request: WebNavigationRequest): WebNavigationDecision {
        val baseDecision = delegate.onNavigation(request)
        if (baseDecision != WebNavigationDecision.ALLOW) {
            return baseDecision
        }
        if (!request.isForMainFrame) {
            return WebNavigationDecision.ALLOW
        }
        if (UrlIdentity.isSameLogicalUrl(request.url, boundUrl)) {
            return WebNavigationDecision.ALLOW
        }
        // 首次加载期间的服务端重定向放行并更新绑定地址；一旦首次加载完成或由用户主动跳转，交由 WebActivity 承接。
        if (!initialLoadCompleted && !request.hasGesture) {
            boundUrl = request.url.trim()
            return WebNavigationDecision.ALLOW
        }
        onOpenExternalPage(request.url)
        return WebNavigationDecision.HANDLED
    }
}
