package com.ryan.wanandroid.core.web.core.cache

import com.jakewharton.disklrucache.DiskLruCache
import com.ryan.wanandroid.common.ext.cacheDirectory
import com.ryan.wanandroid.common.ext.md5
import com.ryan.wanandroid.common.utils.AppContextHolder
import com.ryan.wanandroid.common.utils.AppManager
import java.io.File
import java.io.IOException

/**
 * 单值磁盘 LRU 缓存的通用封装（基于 DiskLruCache 的 valueCount=1 模式）。
 *
 * [HtmlCacheManager] 与 [ResCacheManager] 的磁盘缓存部分逻辑完全一致——
 * 打开/关闭时机、key 统一用 md5、IO 异常统一吞掉——差别只在于存哪个目录、
 * 上限多大。抽成这层基类后，子类只需要声明目录名和容量上限。
 *
 * 所有读写都通过 `synchronized(this)` 串行化，因为 [DiskLruCache] 本身不是
 * 完全线程安全的，且 open/close 的时机需要跨读写操作保持一致。
 */
abstract class BaseDiskCache(
    private val dirName: String,
    private val maxSize: Long,
) {
    private var diskLruCache: DiskLruCache? = null

    private fun openLocked(): DiskLruCache? {
        diskLruCache?.let { if (it.isClosed) diskLruCache = null }
        if (diskLruCache == null) {
            val dir = File(AppManager.app.cacheDirectory, dirName)
            if (!dir.exists()) dir.mkdirs()
            diskLruCache = try {
                DiskLruCache.open(dir, 1, 1, maxSize)
            } catch (e: IOException) {
                onCacheError("open disk cache [$dirName] failed", e)
                null
            }
        }
        return diskLruCache
    }

    protected fun getFromDisk(key: String): String? = synchronized(this) {
        val cache = openLocked() ?: return null
        try {
            cache.get(key.md5())?.getString(0)?.takeIf { it.isNotEmpty() }
        } catch (e: IOException) {
            onCacheError("read disk cache [$dirName] failed, key=$key", e)
            null
        }
    }

    protected fun saveToDisk(key: String, value: String) = synchronized(this) {
        val cache = openLocked() ?: return
        try {
            cache.edit(key.md5())?.apply {
                set(0, value)
                commit()
            }
            cache.flush()
        } catch (e: IOException) {
            onCacheError("write disk cache [$dirName] failed, key=$key", e)
        }
    }

    protected fun hasCached(key: String): Boolean = synchronized(this) {
        val cache = openLocked() ?: return false
        try {
            cache.get(key.md5()) != null
        } catch (_: IOException) {
            false
        }
    }

    /**
     * 统一的缓存异常出口。目前只是打印堆栈，后续接入项目日志组件后替换这里即可，
     * 不用再去每个缓存类里补日志。
     */
    private fun onCacheError(message: String, e: IOException) {
        e.printStackTrace()
    }
}
