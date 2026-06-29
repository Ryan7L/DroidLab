package com.ryan.devdroid.common.core.web.interceptor

import android.net.Uri
import android.webkit.WebResourceResponse
import com.ryan.devdroid.common.core.web.cache.ImageCacheManager
import com.ryan.devdroid.common.core.web.cache.ResCacheManager

/**
 * @author CuiZhen
 * @date 2020/2/25
 */
object WebResUrlInterceptor : BaseWebUrlInterceptor() {
    override fun intercept(
        pageUri: Uri,
        uri: Uri,
        userAgent: String?,
        reqHeaders: Map<String, String>?,
        reqMethod: String?
    ): WebResourceResponse? {
        ResCacheManager.get(uri, userAgent, reqHeaders, reqMethod)?.let { return it }
        ImageCacheManager.get(uri, userAgent, reqHeaders, reqMethod)?.let { return it }
        return null
    }
}