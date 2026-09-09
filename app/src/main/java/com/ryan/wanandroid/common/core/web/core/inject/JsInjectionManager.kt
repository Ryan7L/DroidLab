package com.ryan.wanandroid.common.core.web.core.inject

import android.webkit.WebView
import com.ryan.wanandroid.common.core.web.core.RequestScope
import com.ryan.wanandroid.common.core.web.core.model.WebRequestContext

/**
 * JS 执行器：运行时注入的"落地执行"。
 * 默认实现就是 WebView.evaluateJavascript。
 */
fun interface JsExecutor {
    fun execute(webView: WebView, script: String)
}

object EvaluateJavascriptExecutor : JsExecutor {
    override fun execute(webView: WebView, script: String) {
        webView.evaluateJavascript(script, null)
    }
}

/**
 * 运行时 JS 注入管理器：在 WebViewClient/WebChromeClient 生命周期回调里触发注入。
 *
 * 注意：WebView 的生命周期回调一般只会对主 frame 触发，
 * 如果需要对子 frame 注入，需要额外的触发点。
 */
class JsInjectionManager(
    private val planner: JsInjectionPlanner,
    private val executor: JsExecutor = EvaluateJavascriptExecutor,
) {
    fun onPageStarted(webView: WebView, ctx: WebRequestContext, scope: RequestScope) {
        inject(webView, ctx, scope, InjectionStage.DOCUMENT_START)
    }

    fun onPageFinished(webView: WebView, ctx: WebRequestContext, scope: RequestScope) {
        inject(webView, ctx, scope, InjectionStage.PAGE_FINISHED)
    }

    fun onDomReady(webView: WebView, ctx: WebRequestContext, scope: RequestScope) {
        inject(webView, ctx, scope, InjectionStage.DOM_READY)
    }

    private fun inject(
        webView: WebView, ctx: WebRequestContext, scope: RequestScope, stage: InjectionStage
    ) {
        val scripts = planner.plan(ctx, scope, stage)
        if (scripts.isEmpty()) return
        scripts.forEach { executor.execute(webView, it) }
    }
}
