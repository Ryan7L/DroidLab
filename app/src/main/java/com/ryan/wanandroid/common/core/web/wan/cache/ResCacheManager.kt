package com.ryan.wanandroid.common.core.web.wan.cache

import android.net.Uri
import android.util.LruCache
import android.webkit.WebResourceResponse
import com.ryan.wanandroid.common.core.web.core.cache.BaseDiskCache
import com.ryan.wanandroid.common.core.web.core.cache.fileExtensionOrNull
import com.ryan.wanandroid.common.core.web.core.network.WebHttpClient

/**
 * CSS 等文本类资源的两级缓存管理器。
 *
 * 内存 [LruCache]（100 条）兜底磁盘 [BaseDiskCache]（10MB），磁盘未命中才发网络请求。
 * 目前仅支持 CSS 扩展名，由 [com.ryan.wanandroid.common.core.web.wan.plugin.ResCachePlugin] 调用。
 */
object ResCacheManager : BaseDiskCache(dirName = "web/res", maxSize = DISK_MAX_SIZE) {
    /** 内存缓存，避免每次都走磁盘 IO */
    private val memoryLruCache = LruCache<String, String>(MEMORY_CACHE_MAX_ENTRIES)

    /** 支持的资源扩展名（不区分大小写） */
    private val supportedExtensions = listOf("css")

    /**
     * 尝试从缓存中获取指定 URI 的资源响应。
     *
     * @return 缓存命中时返回 [WebResourceResponse]；未命中或不支持的扩展名返回 null
     */
    fun get(
        uri: Uri,
        userAgent: String?,
        requestHeaders: Map<String, String>?,
        requestMethod: String?
    ): WebResourceResponse? {
        val extension = uri.fileExtensionOrNull() ?: return null
        if (supportedExtensions.none { it.equals(extension, true) }) return null

        val url = uri.toString()
        val cachedContent = getFromCache(url)
            ?: fetchFromNetwork(url, userAgent, requestHeaders, requestMethod)
                ?.also { putToCache(url, it) }

        return cachedContent?.toWebResourceResponse("text/$extension")
    }

    private fun getFromCache(url: String): String? {
        memoryLruCache.get(url)?.takeIf { it.isNotEmpty() }?.let { return it }
        return getFromDisk(url)?.also { memoryLruCache.put(url, it) }
    }

    private fun putToCache(url: String, value: String) {
        memoryLruCache.put(url, value)
        saveToDisk(url, value)
    }

    private fun fetchFromNetwork(url: String, userAgent: String?, headers: Map<String, String>?, method: String?): String? {
        
        return try {
            WebHttpClient.request(url, userAgent, headers, method).execute().use { response ->
                if (response.isSuccessful) response.body.string() else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun String.toWebResourceResponse(mimeType: String): WebResourceResponse {
        return WebResourceResponse(mimeType, Charsets.UTF_8.name(), byteInputStream(Charsets.UTF_8))
    }
}

/** 内存缓存最大条目数 */
private const val MEMORY_CACHE_MAX_ENTRIES = 100

/** 磁盘缓存容量上限：10 MB */
private const val DISK_MAX_SIZE = 10 * 1024 * 1024L
