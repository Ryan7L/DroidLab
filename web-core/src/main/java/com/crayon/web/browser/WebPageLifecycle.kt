package com.crayon.web.browser

import android.webkit.WebView

/**
 * [WebPageHost] 对外暴露的页面与 WebView 生命周期回调；所有方法默认空实现，宿主按需覆写。
 */
interface WebPageLifecycle {
    fun onPageStarted(url: String) = Unit
    fun onPageFinished(url: String) = Unit

    /** 加载进度回调，[progress] 取值 `0..100`。 */
    fun onProgressChanged(progress: Int) = Unit
    fun onTitleChanged(title: String) = Unit
    fun onHistoryChanged(canGoBack: Boolean, canGoForward: Boolean) = Unit

    /** 仅主文档网络/内核级加载失败时回调。 */
    fun onPageError(errorCode: Int, description: String, url: String) = Unit

    /** 仅主文档收到 HTTP 4xx/5xx 响应（如 404 / 410 / 500）时回调。 */
    fun onHttpError(statusCode: Int, reasonPhrase: String, url: String) = Unit

    /** 主文档主动加载或页面跳转被 [WebNavigationPolicy] 拦截时回调。 */
    fun onNavigationBlocked(url: String) = Unit

    /** 渲染进程异常退出后回调，[didCrash] 为 `true` 表示进程崩溃、`false` 表示被系统内存回收。 */
    fun onRenderProcessGone(didCrash: Boolean) = Unit

    /** 渲染进程异常退出并已成功重建且完成页面加载后回调。 */
    fun onRendererRecovered() = Unit
    fun onFullscreenChanged(fullscreen: Boolean) = Unit
    fun onDownloadRequested(request: WebDownloadRequest) = Unit

    /** WebView 首次创建或渲染进程崩溃重建完成后回调，宿主可在此注册 `WebMessageListener`。 */
    fun onWebViewReady(webView: WebView) = Unit

    /** WebView 销毁前回调，宿主应在此解绑 `WebMessageListener` 等持有引用。 */
    fun onWebViewReleasing(webView: WebView) = Unit
}
