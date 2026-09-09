package com.ryan.wanandroid.common.core.web.wan.client

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.text.TextUtils
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.net.toUri
import com.ryan.wanandroid.common.core.web.core.WebViewCallbackManager

/**
 * WebViewClient 实现：负责资源拦截、页面路由跳转控制。
 *
 * 从 [com.ryan.wanandroid.common.core.web.WebViewWrapper] 中提取为独立类。
 * 通过 [Host] 接口与 WebViewWrapper 通信。
 */
class WanWebViewClient(
    private val callbacks: WebViewCallbackManager,
    private val host: Host,
) : WebViewClient() {

    /** 供 WanWebViewClient 访问 WebViewWrapper 状态和方法的接口。 */
    interface Host {
        var currentLink: String?
        var currentTitle: String?
        var allowOpenOtherApp: Boolean
        var allowRedirect: Boolean
        fun updateCurrentTitle(url: String, title: String): Boolean
        fun syncCookiesForWanAndroid(url: String?)
        /** 获取当前页面 URL（委托给 WebView）。 */
        val pageUrl: String
        /** 根据白名单/黑名单策略判断是否拦截该 URL。由调用方实现。 */
        fun shouldInterceptByHostPolicy(host: String?): Boolean = false
    }

    private fun shouldInterceptRequest(
        reqUri: Uri, reqHeaders: Map<String, String>?, reqMethod: String?,
        isMainFrame: Boolean = true
    ): WebResourceResponse? {
        val urlString = reqUri.toString()
        host.syncCookiesForWanAndroid(urlString)
        return callbacks.interceptUrlInterceptor?.onInterceptUrl(reqUri, reqHeaders, reqMethod, isMainFrame)
    }

    private fun shouldOverrideUrlLoading(view: WebView, uri: Uri): Boolean {
        val originalUrl = view.originalUrl
        val hit = view.hitTestResult

        // 处理非用户点击触发的重定向
        if (hit.type == WebView.HitTestResult.UNKNOWN_TYPE || TextUtils.isEmpty(hit.extra)) {
            if (!host.allowRedirect) {
                if (!TextUtils.isEmpty(originalUrl) && (originalUrl!!.startsWith("http://") || originalUrl.startsWith("https://"))) {
                    return true
                }
            }
        }

        val scheme = uri.scheme
        // 对于非 http/https 协议，尝试唤起外部应用
        if (scheme != "http" && scheme != "https") {
            if (host.allowOpenOtherApp) {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, uri)
                    view.context.startActivity(intent)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            return true
        }

        // 外部拦截器逻辑
        if (callbacks.overrideUrlInterceptor?.onOverrideUrl(uri.toString()) == true) {
            return true
        }

        // 根据调用方注入的策略判断是否拦截 URL
        return host.shouldInterceptByHostPolicy(uri.host)
    }

    @Deprecated("Deprecated in Java")
    override fun shouldInterceptRequest(view: WebView, url: String): WebResourceResponse? {
        return shouldInterceptRequest(url.toUri(), null, null)
    }

    override fun shouldInterceptRequest(
        view: WebView, request: WebResourceRequest
    ): WebResourceResponse? {
        return shouldInterceptRequest(request.url, request.requestHeaders, request.method, request.isForMainFrame)
    }

    @Deprecated("Deprecated in Java")
    override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
        return shouldOverrideUrlLoading(view, url.toUri())
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        return shouldOverrideUrlLoading(view, request.url)
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        host.currentLink = url
        host.currentTitle = null
        if (host.updateCurrentTitle(url, url)) {
            callbacks.onPageTitleCallback?.onReceivedTitle(host.pageUrl)
        }
        callbacks.onPageLoadCallback?.onPageStarted()
        callbacks.pluginDispatcher?.onPageStarted(view, url)
    }

    override fun onPageFinished(view: WebView, url: String) {
        super.onPageFinished(view, url)
        if (host.updateCurrentTitle(url, view.title ?: "")) {
            callbacks.onPageTitleCallback?.onReceivedTitle(view.title ?: "")
        }
        callbacks.onPageLoadCallback?.onPageFinished()
        callbacks.pluginDispatcher?.onPageFinished(view, url)
    }

    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        callbacks.onHistoryUpdateCallback?.onHistoryUpdate(isReload)
    }
}
