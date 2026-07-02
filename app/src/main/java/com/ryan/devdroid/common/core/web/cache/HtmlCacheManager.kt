package com.ryan.devdroid.common.core.web.cache

import com.jakewharton.disklrucache.DiskLruCache
import com.ryan.devdroid.common.core.web.interceptor.WebHttpClient
import com.ryan.devdroid.common.core.web.interceptor.WebHttpClient.stringRespBody
import com.ryan.devdroid.common.ext.cacheDirectory
import com.ryan.devdroid.common.ext.md5
import com.ryan.devdroid.common.utils.AppContextHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

object HtmlCacheManager : CoroutineScope by GlobalScope {
    private const val diskMaxSize = 10 * 1024 * 1024L
    private var diskLruCache: DiskLruCache? = null
    private val submitJobs = hashMapOf<String, Job>()

    private fun openDiskLruCache() {
        diskLruCache?.let {
            if (it.isClosed) {
                diskLruCache = null
            }
        }
        if (diskLruCache == null) {
            
            val file = File(AppContextHolder.applicationContext.cacheDirectory, "web/html")
            if (!file.exists()) {
                file.mkdirs()
            }
            try {
                diskLruCache = DiskLruCache.open(file, 1, 1, diskMaxSize)
            } catch (e: IOException) {
            }
        }
    }

    @Suppress("UNREACHABLE_CODE")
    fun submit(url: String) {
        // 暂时屏蔽自动缓存列表文章html
        return
        synchronized(this) {
            launch(Dispatchers.IO) {
                if (!hasSaved(url)) {
                    val html = WebHttpClient.request(url, "Mozilla/5.0 (Linux; Android 6.0; Nexus 5 Build/MRA58N) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/87.0.4280.88 Mobile Safari/537.36", null, "GET")
                        .stringRespBody()
                    if (html != null) {
                        save(url, html)
                    }
                }
            }.apply {
                submitJobs[url] = this
                this.invokeOnCompletion {
                    submitJobs.remove(url)
                }
            }
        }
    }

    fun get(url: String): String? {
        synchronized(this) {
            submitJobs[url]?.cancel()
            openDiskLruCache()
            val diskLruCache = diskLruCache ?: return@synchronized
            val key = url.md5()
            try {
                diskLruCache.get(key)?.let {
                    val html = it.getString(0)
                    if (html.isNotEmpty()) {
                        return html
                    }
                }
            } catch (e: IOException) {
            }
        }
        return null
    }

    fun save(url: String, html: String) {
        synchronized(this) {
            openDiskLruCache()
            val diskLruCache = diskLruCache ?: return@synchronized
            val key = url.md5()
            try {
                val editor: DiskLruCache.Editor = diskLruCache.edit(key)
                editor[0] = html
                editor.commit()
                diskLruCache.flush()
            } catch (e: IOException) {
            }
        }
    }

    private fun hasSaved(url: String): Boolean {
        openDiskLruCache()
        val key = url.md5()
        try {
            diskLruCache?.get(key)?.let {
                return true
            }
        } catch (e: IOException) {
        }
        return false
    }
}