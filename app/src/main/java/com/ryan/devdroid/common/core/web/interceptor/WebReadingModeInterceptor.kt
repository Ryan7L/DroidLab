package com.ryan.devdroid.common.core.web.interceptor

import android.net.Uri
import android.webkit.WebResourceResponse
import com.ryan.devdroid.common.core.web.cache.HtmlCacheManager
import com.ryan.devdroid.common.core.web.cache.ReadingModeManager
import com.ryan.devdroid.common.core.web.css.CssStyleManager
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/**
 * 阅读模式拦截器：命中配置的正文页 URL 规则时，抓取/读取缓存的 HTML，
 * 插入阅读模式样式后返回给 WebView，替代其原始页面内容。
 */
object WebReadingModeInterceptor : BaseWebUrlInterceptor() {
    
    // urlRegexBean.regex 来自服务端下发配置，内容变化频率很低，
    // 而 intercept() 会对页面内每一个资源请求都触发一次——
    // 按规则字符串缓存已编译的 Pattern，避免重复编译的开销。
    private val compiledPatternCache = ConcurrentHashMap<String, Pattern>()
    
    override fun doIntercept(
        pageUri: Uri,
        uri: Uri,
        userAgent: String?,
        reqHeaders: Map<String, String>?,
        reqMethod: String?
    ): WebResourceResponse? {
        if (reqMethod != "GET") return null
        val urlRegexBean = ReadingModeManager.getUrlRegexBeanForHost(uri.host) ?: return null
        val url = uri.toString()
        
        val pattern = getCompiledPattern(urlRegexBean.regex) ?: return null
        if (!pattern.matcher(url).find()) return null
        
        var html = HtmlCacheManager.get(url)
        if (html == null) {
            html = WebHttpClient.request(url, userAgent, reqHeaders, reqMethod).resp()
                ?.also { HtmlCacheManager.save(url, it) }
        }
        html ?: return null
        
        if (html.isNotEmpty()) {
            html = CssStyleManager.addStyle(html, urlRegexBean.name)
        }
        
        return WebResourceResponse(
            "text/html",
            "utf-8",
            ByteArrayInputStream(html.toByteArray(Charsets.UTF_8))
        )
    }
    
    /**
     * 获取已编译的正则，命中缓存则直接返回；服务端下发的规则字符串若本身非法
     * （[PatternSyntaxException]），记录并返回 null，让本次请求安全地放弃拦截，
     * 而不是让编译异常经由 [BaseWebUrlInterceptor] 的兜底才被动接住。
     */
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