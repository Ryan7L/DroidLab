package com.ryan.wanandroid.common.core.web.core.plugin

import android.webkit.WebView
import com.ryan.wanandroid.common.core.web.core.RequestScope
import com.ryan.wanandroid.common.core.web.core.model.WebRequestContext
import com.ryan.wanandroid.common.core.web.core.model.WebResponse

/**
 * 插件分发器 — 替代原来的手动链式拦截调用。
 *
 * 持有所有注册的 [WebViewPlugin]，在 shouldInterceptRequest 中按优先级分发；
 * 在页面生命周期回调中广播给所有已启用的插件。
 *
 * 使用方式：
 * ```
 * val dispatcher = WebViewPluginDispatcher().apply {
 *     register(ReadingModePlugin(...))
 *     register(ResCachePlugin())
 *     register(ImageCachePlugin())
 * }
 * // 在 WebViewClient.shouldInterceptRequest 中:
 * dispatcher.intercept(requestContext)
 * ```
 */
class WebViewPluginDispatcher {
    private val plugins = mutableListOf<WebViewPlugin>()
    private val scope = RequestScope()

    /** 注册插件并按优先级重新排序。 */
    fun register(plugin: WebViewPlugin) {
        plugins.add(plugin)
        plugins.sortByDescending { it.priority }
    }

    /** 移除插件。 */
    fun unregister(plugin: WebViewPlugin) {
        plugins.remove(plugin)
    }

    /** 按优先级依次尝试各插件，返回第一个非 null 响应。 */
    fun intercept(requestContext: WebRequestContext): WebResponse? {
        for (plugin in plugins) {
            if (!plugin.enabled || !plugin.match(requestContext)) continue
            val response = runCatching { plugin.intercept(requestContext, scope) }.getOrNull()
            if (response != null) return response
        }
        return null
    }

    /** 广播页面开始加载事件。 */
    fun onPageStarted(webView: WebView, url: String) {
        plugins.filter { it.enabled }.forEach {
            runCatching { it.onPageStarted(webView, url) }
        }
    }

    /** 广播页面加载完成事件。 */
    fun onPageFinished(webView: WebView, url: String) {
        plugins.filter { it.enabled }.forEach {
            runCatching { it.onPageFinished(webView, url) }
        }
    }

    /** 取消所有插件并清理作用域。 */
    fun cancel() {
        scope.cancelAll()
        plugins.forEach { runCatching { it.cancel() } }
    }
}
