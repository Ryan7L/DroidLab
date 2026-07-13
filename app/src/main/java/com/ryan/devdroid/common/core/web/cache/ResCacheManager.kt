package com.ryan.devdroid.common.core.web.cache

import android.net.Uri
import android.util.LruCache
import android.webkit.WebResourceResponse
import com.ryan.devdroid.common.core.web.interceptor.WebHttpClient
import com.ryan.devdroid.common.core.web.interceptor.WebResUrlInterceptor.resp

/**
 * CSS 等文本类资源的两级缓存：内存 LruCache 兜底磁盘 DiskLruCache，磁盘未命中才发网络请求。
 */
object ResCacheManager : BaseDiskCache(dirName = "web/res", maxSize = 10 * 1024 * 1024L) {
    private val memoryLruCache = LruCache<String, String>(100)
    private val supportExts = arrayListOf("css")
    
    fun get(
        uri: Uri,
        userAgent: String?,
        reqHeaders: Map<String, String>?,
        reqMethod: String?
    ): WebResourceResponse? {
        val ext = uri.fileExtensionOrNull() ?: return null
        if (supportExts.none { it.equals(ext, true) }) return null
        
        val url = uri.toString()
        val res = getFromCache(url)
            ?: WebHttpClient.request(url, userAgent, reqHeaders, reqMethod).resp()
                ?.also { putToCache(url, it) }
        
        return res?.toWebResourceResponse("text/$ext")
    }
    
    private fun getFromCache(url: String): String? {
        memoryLruCache.get(url)?.takeIf { it.isNotEmpty() }?.let { return it }
        return getFromDisk(url)?.also { memoryLruCache.put(url, it) }
    }
    
    private fun putToCache(url: String, value: String) {
        memoryLruCache.put(url, value)
        saveToDisk(url, value)
    }
    
    private fun String.toWebResourceResponse(mimeType: String): WebResourceResponse {
        return WebResourceResponse(mimeType, Charsets.UTF_8.name(), byteInputStream(Charsets.UTF_8))
    }
}