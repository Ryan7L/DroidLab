package com.crayon.web.reader

import android.webkit.WebResourceResponse
import com.crayon.web.browser.WebAssetHost
import com.crayon.web.browser.WebRequestInterceptor
import com.crayon.web.browser.WebResourceRequestInfo
import com.crayon.web.util.ContentUtils
import java.io.ByteArrayInputStream
import java.util.Locale

/**
 * 阅读页子资源请求守卫：放行本地安全来源资源，远程仅允许图片，其余脚本/样式/字体/XHR/子框架均返回 403。
 *
 * 与模板 CSP 表达一致策略，用于兜底旧版 WebView 对 CSP 覆盖不完整的场景。
 */
class ReaderRequestGuard : WebRequestInterceptor {
    override fun intercept(request: WebResourceRequestInfo): WebResourceResponse? {
        val host = request.url.host
        if (host.equals(WebAssetHost.HOST, ignoreCase = true)) return null
        // loadDataWithBaseURL 的主文档请求可能以 data:/about: 出现，属宿主生成内容而非远程请求。
        val scheme = request.url.scheme?.lowercase(Locale.ROOT)
        if (scheme == "data" || scheme == "about") return null
        if (!ContentUtils.isHttpOrHttps(request.url.toString())) return blockedResponse()

        val destination = request.requestHeaders.entries
            .firstOrNull { it.key.equals("Sec-Fetch-Dest", ignoreCase = true) }
            ?.value
            ?.lowercase(Locale.ROOT)

        if (destination != null) {
            return if (destination in ALLOWED_DESTINATIONS) null else blockedResponse()
        }

        // 缺少 Sec-Fetch-Dest 时仅按明确非图片扩展名保守拦截，避免误杀无扩展名的 CDN 图片链接。
        val path = request.url.path.orEmpty().lowercase(Locale.ROOT)
        return if (path.endsWithAny(BLOCKED_EXTENSIONS)) blockedResponse() else null
    }

    private fun String.endsWithAny(extensions: List<String>): Boolean =
        extensions.any { endsWith(it) }

    private fun blockedResponse(): WebResourceResponse = WebResourceResponse(
        "text/plain",
        "utf-8",
        403,
        "Forbidden",
        emptyMap(),
        ByteArrayInputStream(ByteArray(0)),
    )

    private companion object {
        val ALLOWED_DESTINATIONS = setOf("image", "imageset")

        val BLOCKED_EXTENSIONS = listOf(
            ".js",
            ".mjs",
            ".css",
            ".woff",
            ".woff2",
            ".ttf",
            ".otf",
            ".json",
            ".xml",
            ".html",
            ".htm",
        )
    }
}
