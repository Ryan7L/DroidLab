package com.ryan.devdroid.common.core.web.interceptor

import android.net.Uri
import android.webkit.WebResourceResponse

/**
 * WebView 资源拦截器：在 WebView 发起某个资源请求前介入，决定是否用自定义内容
 * （磁盘缓存/网络抓取的结果）替代 WebView 内核自身的网络加载。
 *
 * 实现约定：
 * - [intercept] 可能被并发调用（同一页面的多个资源请求可能同时触发），
 *   实现必须是线程安全的（参见 [BaseWebUrlInterceptor] 对网络请求的登记方式）；
 * - [intercept] 必须同步返回结果，这是 Android
 *   [android.webkit.WebViewClient.shouldInterceptRequest] 本身的调用契约决定的，
 *   不支持先返回、之后异步补充数据；
 * - 返回 null 表示"本拦截器不处理该请求"，交还给 WebView 自己走网络加载；
 * - 大多数实现应继承 [BaseWebUrlInterceptor] 而不是直接实现本接口，
 *   以获得统一的请求取消管理和异常兜底能力。
 */
interface WebUrlInterceptor {
    fun intercept(
        pageUri: Uri,
        uri: Uri,
        userAgent: String?,
        reqHeaders: Map<String, String>?,
        reqMethod: String?
    ): WebResourceResponse?
    
    /**
     * 取消该拦截器当前正在进行中的所有异步工作（如网络请求），
     * 典型调用时机是所属页面销毁或离开时。
     */
    fun cancel()
}