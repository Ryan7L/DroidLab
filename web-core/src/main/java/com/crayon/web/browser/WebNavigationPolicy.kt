package com.crayon.web.browser

import com.crayon.web.util.ContentUtils

/**
 * WebView 导航拦截回调的请求上下文。
 *
 * @property isForMainFrame 是否为主文档跳转；子框架加载时为 `false`。
 * @property isRedirect 是否由服务端重定向触发。
 * @property hasGesture 是否由用户手势直接触发（可用于拦截静默外部拉起）。
 */
data class WebNavigationRequest(
    val url: String,
    val isForMainFrame: Boolean = true,
    val isRedirect: Boolean = false,
    val hasGesture: Boolean = false,
)

/** 导航拦截决策结果。 */
enum class WebNavigationDecision {
    /** 放行并在当前 WebView 内加载。 */
    ALLOW,

    /** 拦截并丢弃该次跳转。 */
    BLOCK,

    /** 拦截 WebView 加载，并交由系统浏览器或外部应用处理。 */
    OPEN_EXTERNAL,

    /** 宿主已接管该次跳转（如交由其他页面打开），终止当前 WebView 导航但不触发违规拦截提示。 */
    HANDLED,
}

/**
 * WebView URL 导航决策接口。异常时由 [WebPageHost] 默认降级为 [WebNavigationDecision.BLOCK]。
 */
fun interface WebNavigationPolicy {
    fun onNavigation(request: WebNavigationRequest): WebNavigationDecision

    companion object {
        /** 默认仅允许 http/https 留在 WebView 内，其余协议一律阻断。 */
        val HTTP_ONLY: WebNavigationPolicy = WebNavigationPolicy { request ->
            if (ContentUtils.isHttpOrHttps(request.url)) {
                WebNavigationDecision.ALLOW
            } else {
                WebNavigationDecision.BLOCK
            }
        }
    }
}
