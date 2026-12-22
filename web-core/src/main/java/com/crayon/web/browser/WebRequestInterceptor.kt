package com.crayon.web.browser

import android.net.Uri
import android.webkit.WebResourceResponse

/**
 * 传入 [WebRequestInterceptor.intercept] 的只读资源请求信息。
 */
data class WebResourceRequestInfo(
    val url: Uri,
    val method: String,
    val requestHeaders: Map<String, String>,
    val isForMainFrame: Boolean,
)

/**
 * 同步资源请求拦截扩展点。
 *
 * 运行在 WebView IO 线程的 `shouldInterceptRequest` 回调中，仅允许内存判断、轻量本地读取
 * 或返回阻断响应；禁止执行阻塞网络请求、JS 求值或数据库长事务。
 */
fun interface WebRequestInterceptor {
    /** 返回非 `null` 表示接管并替代该请求响应，返回 `null` 继续交由后续拦截器或 WebView 默认处理。 */
    fun intercept(request: WebResourceRequestInfo): WebResourceResponse?
}
