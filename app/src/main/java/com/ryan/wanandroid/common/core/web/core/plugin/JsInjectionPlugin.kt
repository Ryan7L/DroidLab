package com.ryan.wanandroid.common.core.web.core.plugin

import android.webkit.WebView
import com.ryan.wanandroid.common.core.web.core.RequestScope
import com.ryan.wanandroid.common.core.web.core.inject.EvaluateJavascriptExecutor
import com.ryan.wanandroid.common.core.web.core.inject.InjectionStage
import com.ryan.wanandroid.common.core.web.core.inject.JsExecutor
import com.ryan.wanandroid.common.core.web.core.inject.JsInjectionPlanner
import com.ryan.wanandroid.common.core.web.core.model.WebRequestContext
import com.ryan.wanandroid.common.core.web.core.model.WebResponse

/**
 * JS 注入插件：在页面生命周期回调中注入服务端配置的 JS 脚本。
 *
 * 不拦截资源请求（intercept 始终返回 null），只利用 [onPageStarted] / [onPageFinished]
 * 钩子在合适的时机执行脚本。
 */
class JsInjectionPlugin(
    private val planner: JsInjectionPlanner,
    private val executor: JsExecutor = EvaluateJavascriptExecutor,
) : WebViewPlugin {
    override val name = "JsInjection"
    override val priority = 90
    override var enabled = true

    override fun match(requestContext: WebRequestContext): Boolean = false

    override fun intercept(requestContext: WebRequestContext, scope: RequestScope): WebResponse? = null

    override fun onPageStarted(webView: WebView, url: String) {
        val pageContext = buildPageContext(url)
        val scripts = planner.plan(pageContext, RequestScope(), InjectionStage.DOCUMENT_START)
        scripts.forEach { executor.execute(webView, it) }
    }

    override fun onPageFinished(webView: WebView, url: String) {
        val pageContext = buildPageContext(url)
        val scripts = planner.plan(pageContext, RequestScope(), InjectionStage.PAGE_FINISHED)
        scripts.forEach { executor.execute(webView, it) }
    }

    private fun buildPageContext(url: String) = WebRequestContext(
        pageUrl = url,
        url = url,
        method = "GET",
        requestHeaders = null,
        userAgent = null,
        isMainFrame = true,
    )
}
