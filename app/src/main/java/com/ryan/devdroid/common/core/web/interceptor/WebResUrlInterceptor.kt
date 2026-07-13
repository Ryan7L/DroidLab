package com.ryan.devdroid.common.core.web.interceptor

import android.net.Uri
import android.webkit.WebResourceResponse
import com.ryan.devdroid.common.core.web.cache.ImageCacheManager
import com.ryan.devdroid.common.core.web.cache.ResCacheManager

/**
 * 静态资源拦截器：依次尝试用 CSS 缓存、图片缓存回应请求，
 * 两者都不处理（非支持的资源类型）则放行，交还给 WebView 自己加载。
 */
object WebResUrlInterceptor : BaseWebUrlInterceptor() {
    override fun doIntercept(
        pageUri: Uri,
        uri: Uri,
        userAgent: String?,
        reqHeaders: Map<String, String>?,
        reqMethod: String?
    ): WebResourceResponse? {
        ResCacheManager.get(uri, userAgent, reqHeaders, reqMethod)?.let { return it }
        ImageCacheManager.get(uri)?.let { return it }
        return null
    }
}