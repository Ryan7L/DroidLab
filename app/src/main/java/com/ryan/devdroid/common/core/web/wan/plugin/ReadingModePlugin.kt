package com.ryan.devdroid.common.core.web.wan.plugin

import android.net.Uri
import com.ryan.devdroid.common.core.web.wan.cache.HtmlCacheManager
import com.ryan.devdroid.common.core.web.wan.cache.ReadingModeManager
import com.ryan.devdroid.common.core.web.wan.inject.CssStyleManager
import com.ryan.devdroid.common.core.web.core.RequestScope
import com.ryan.devdroid.common.core.web.core.network.WebHttpClient
import com.ryan.devdroid.common.core.web.core.network.WebHttpClient.stringRespBody
import com.ryan.devdroid.common.core.web.core.model.WebBody
import com.ryan.devdroid.common.core.web.core.model.WebRequestContext
import com.ryan.devdroid.common.core.web.core.model.WebResponse
import com.ryan.devdroid.common.core.web.core.plugin.WebViewPlugin
import okhttp3.Call
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException
import androidx.core.net.toUri
/**
 * 阅读模式插件
 *
 * 命中服务端配置的正文页 URL 规则时，抓取/读取缓存的 HTML，
 * 插入阅读模式样式后返回给 WebView，替代其原始页面内容。
 *
 * 职责：
 * 1. 根据 [ReadingModeManager] 的规则判断是否拦截
 * 2. 从缓存或网络获取 HTML
 * 3. 通过 [CssStyleManager] 注入阅读模式样式
 */
class ReadingModePlugin : WebViewPlugin {
    override val name = "ReadingMode"
    override val priority = 100
    override var enabled = true

    // urlRegexBean.regex 来自服务端下发，变化频率低，缓存编译后的 Pattern
    private val compiledPatternCache = ConcurrentHashMap<String, Pattern>()

    // 追踪进行中的网络请求，cancel() 时统一取消
    private val activeCalls = CopyOnWriteArrayList<Call>()

    override fun match(requestContext: WebRequestContext): Boolean {
        if (requestContext.method != "GET") return false
        val host = requestContext.url.toUri().host ?: return false
        return ReadingModeManager.getUrlRegexBeanForHost(host) != null
    }

    override fun intercept(requestContext: WebRequestContext, scope: RequestScope): WebResponse? {
        val uri = requestContext.url.toUri()
        if (requestContext.method != "GET") return null

        val urlRegexBean = ReadingModeManager.getUrlRegexBeanForHost(uri.host) ?: return null
        val url = uri.toString()

        val pattern = getCompiledPattern(urlRegexBean.regex) ?: return null
        if (!pattern.matcher(url).find()) return null

        var html = HtmlCacheManager.get(url)
        if (html == null) {
            html = fetchHtml(url, requestContext.userAgent, requestContext.requestHeaders, requestContext.method)
                ?.also { HtmlCacheManager.save(url, it) }
        }
        html ?: return null

        if (html.isNotEmpty()) {
            html = CssStyleManager.addStyle(html, urlRegexBean.name)
        }

        return WebResponse(
            mimeType = "text/html",
            encoding = "utf-8",
            body = WebBody.Text(html),
        )
    }

    override fun cancel() {
        activeCalls.forEach { runCatching { it.cancel() } }
        activeCalls.clear()
    }

    private fun fetchHtml(
        url: String,
        userAgent: String?,
        headers: Map<String, String>?,
        method: String?
    ): String? {
        val call = WebHttpClient.request(url, userAgent, headers, method)
        activeCalls.add(call)
        return try {
            call.stringRespBody()
        } finally {
            activeCalls.remove(call)
        }
    }

    private fun getCompiledPattern(regex: String): Pattern? {
        compiledPatternCache[regex]?.let { return it }
        return try {
            Pattern.compile(regex).also { compiledPatternCache[regex] = it }
        } catch (e: PatternSyntaxException) {
            e.printStackTrace()
            null
        }
    }
}
