package com.ryan.wanandroid.common.core.web.core.plugin

import android.webkit.WebView
import com.ryan.wanandroid.common.core.web.core.RequestScope
import com.ryan.wanandroid.common.core.web.core.model.WebRequestContext
import com.ryan.wanandroid.common.core.web.core.model.WebResponse

/**
 * WebView 插件接口 — 资源拦截 / 页面改写功能的统一抽象。
 *
 * 每个插件声明自己关心的请求范围（[match]）、处理逻辑（[intercept]）、
 * 以及页面生命周期钩子（[onPageStarted] / [onPageFinished]）。
 * 由 [WebViewPluginDispatcher] 按优先级统一调度。
 *
 * 设计原则：
 * - [match] 是轻量判断，不含网络/IO；
 * - [intercept] 必须同步返回（WebView shouldInterceptRequest 的调用契约）；
 * - 插件通过 [enabled] 可动态开关；
 * - 优先级越大越先执行。
 */
interface WebViewPlugin {
    /** 插件名称，用于日志和调试。 */
    val name: String

    /**
     * 优先级，越大越先执行。
     * 建议区间：
     * - 100+：HTML 改写（阅读模式等，会截断下游处理）
     * - 50：静态资源缓存
     * - 0：兜底或低优先级
     */
    val priority: Int get() = 0

    /** 是否启用，可动态开关。 */
    var enabled: Boolean

    /** 是否处理该请求（轻量判断，不含网络/IO）。 */
    fun match(requestContext: WebRequestContext): Boolean

    /**
     * 执行拦截并返回响应；返回 null 表示不处理，交给下一个插件。
     *
     * shouldInterceptRequest 是同步返回契约，因此必须同步完成。
     */
    fun intercept(requestContext: WebRequestContext, scope: RequestScope): WebResponse?

    /** 页面开始加载时的钩子（可选）。 */
    fun onPageStarted(webView: WebView, url: String) {}

    /** 页面加载完成时的钩子（可选）。 */
    fun onPageFinished(webView: WebView, url: String) {}

    /** 清理资源，在页面销毁时调用。 */
    fun cancel() {}
}
