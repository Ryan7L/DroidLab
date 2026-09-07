package com.ryan.devdroid.common.core.web.plugin

import android.net.Uri
import com.ryan.devdroid.common.core.web.cache.ResCacheManager
import com.ryan.devdroid.common.core.web.cache.ImageCacheManager
import com.ryan.devdroid.common.core.web.dispatch.RequestScope
import com.ryan.devdroid.common.core.web.model.WebBody
import com.ryan.devdroid.common.core.web.model.WebRequestContext
import com.ryan.devdroid.common.core.web.model.WebResponse

/**
 * 资源缓存插件：将原来的 [WebResUrlInterceptor] 拆分为一个独立插件。
 *
 * 依次尝试 CSS 缓存和图片缓存，两者都不处理则返回 null，交给下一个插件。
 * 对应原 [WebResUrlInterceptor] + [ResCacheManager] + [ImageCacheManager] 的组合逻辑。
 */
class ResCachePlugin : WebViewPlugin {
    override val name = "ResCache"
    override val priority = 50
    override var enabled = true

    override fun match(requestContext: WebRequestContext): Boolean = true

    override fun intercept(requestContext: WebRequestContext, scope: RequestScope): WebResponse? {
        val uri = Uri.parse(requestContext.url)

        // 尝试 CSS 资源缓存（原 ResCacheManager 逻辑）
        ResCacheManager.get(uri, requestContext.userAgent, requestContext.requestHeaders, requestContext.method)
            ?.let { return it.toWebResponse() }

        // 尝试图片缓存（原 ImageCacheManager 逻辑）
        ImageCacheManager.get(uri)
            ?.let { return it.toWebResponse() }

        return null
    }

    override fun cancel() {
        // ResCacheManager 和 ImageCacheManager 是 object 单例，
        // 内部没有需要取消的长连接，此处无需操作。
    }

    private fun android.webkit.WebResourceResponse.toWebResponse(): WebResponse {
        return WebResponse(
            mimeType = mimeType ?: "application/octet-stream",
            encoding = encoding,
            body = WebBody.Stream(data),
            responseHeaders = responseHeaders,
        )
    }
}
