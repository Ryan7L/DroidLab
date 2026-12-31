package per.goweii.wanandroid.core.util.file

import android.content.Context
import android.webkit.WebView
import coil3.imageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.network.RetrofitClient
import per.goweii.wanandroid.core.web.reader.WanArticleStore
import java.io.File

/**
 * 应用缓存目录统一管理与安全清理工具。
 *
 * 目录规范（统一收口至内部 `cacheDir`，与 `res/xml/file_path.xml` 白名单严格对齐）：
 * - `cacheDir/image_cache/`：Coil 3 图片磁盘缓存（由 Coil DiskCache 管理）
 * - `cacheDir/http_cache/`：OkHttp HTTP 磁盘缓存（由 OkHttp Cache 管理）
 * - `cacheDir/web-reader/`：阅读器正文磁盘缓存（由 [WanArticleStore] 按会话命名空间管理）
 * - `cacheDir/shared_images/`：图片分享与预览临时缓存（24 小时 / 20 MB 自动裁剪）
 * - `cacheDir/apk/`：应用更新 APK 下载缓存（7 天自动清理）
 *
 * 清理时严禁直接 `rm -rf` 正在运行中的 DiskLruCache 目录，而是按模块通过各组件官方 API 安全清空，
 * 并且仅清除 WebView 磁盘缓存，保留 Cookie / WebStorage 与用户业务数据（Room / SP）。
 */
object CacheUtils {

    private const val TAG = "CacheUtils"

    const val IMAGE_CACHE_DIR = "image_cache"
    const val HTTP_CACHE_DIR = "http_cache"
    const val READER_CACHE_DIR = "web-reader"
    const val SHARED_IMAGES_DIR = "shared_images"
    const val APK_CACHE_DIR = "apk"

    const val SHARED_IMAGES_MAX_AGE_MS = 24L * 60L * 60L * 1000L
    // 需不低于图片预览单图下载上限（30 MiB），避免 20–30 MiB 大图落盘或下次启动即被裁剪删除。
    const val SHARED_IMAGES_MAX_BYTES = 40L * 1024L * 1024L
    const val APK_MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L
    const val APK_MAX_BYTES = 200L * 1024L * 1024L

    /** 受专门组件托管的 `cacheDir` 子目录，清理杂项时跳过以免破坏运行中的 DiskLruCache 或系统目录。 */
    internal val MANAGED_CACHE_DIRS = setOf(
        IMAGE_CACHE_DIR,
        HTTP_CACHE_DIR,
        READER_CACHE_DIR,
        SHARED_IMAGES_DIR,
        APK_CACHE_DIR,
        "WebView",
        "org.chromium.android_webview",
    )

    /** 获取应用内部缓存根目录路径。 */
    @JvmStatic
    fun getCacheDir(context: Context = AppManager.app): String =
        context.applicationContext.cacheDir.absolutePath

    /** 获取统一的分享与预览图片临时目录（`cacheDir/shared_images`）。 */
    @JvmStatic
    fun getSharedImagesDir(context: Context = AppManager.app): File =
        File(context.applicationContext.cacheDir, SHARED_IMAGES_DIR).apply { mkdirs() }

    /** 获取统一的应用更新 APK 缓存目录（`cacheDir/apk`）。 */
    @JvmStatic
    fun getApkCacheDir(context: Context = AppManager.app): File =
        File(context.applicationContext.cacheDir, APK_CACHE_DIR).apply { mkdirs() }

    /** 裁剪超过 24 小时或超出 40 MiB 上限的分享/预览临时图片。 */
    @JvmStatic
    @JvmOverloads
    fun pruneSharedImagesCache(
        context: Context = AppManager.app,
        nowMs: Long = System.currentTimeMillis(),
        protectedFileName: String? = null,
    ) {
        val dir = File(context.applicationContext.cacheDir, SHARED_IMAGES_DIR)
        FileUtils.pruneDirectory(
            dir = dir,
            maxAgeMs = SHARED_IMAGES_MAX_AGE_MS,
            maxBytes = SHARED_IMAGES_MAX_BYTES,
            nowMs = nowMs,
            protectedFileNames = setOfNotNull(protectedFileName),
        )
    }

    /** 清理超过 7 天的历史更新 APK 以及旧版本遗留在缓存根目录的 `.apk`/`.apk.part` 文件。 */
    @JvmStatic
    fun pruneApkCache(
        context: Context = AppManager.app,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val appContext = context.applicationContext
        val apkDir = File(appContext.cacheDir, APK_CACHE_DIR)
        FileUtils.pruneDirectory(
            dir = apkDir,
            maxAgeMs = APK_MAX_AGE_MS,
            maxBytes = APK_MAX_BYTES,
            nowMs = nowMs,
        )
        // 清理历史版本散落在 cacheDir / externalCacheDir 根目录的旧 APK 文件
        deleteLegacyRootApks(appContext.cacheDir)
        if (FileUtils.isSDCardAlive()) {
            appContext.externalCacheDir?.let(::deleteLegacyRootApks)
        }
    }

    /** 启动阶段异步裁剪过期临时缓存（分享临时图 + 历史更新 APK）。 */
    @JvmStatic
    fun pruneExpiredTempCaches(
        context: Context = AppManager.app,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        pruneSharedImagesCache(context, nowMs)
        pruneApkCache(context, nowMs)
    }

    /** 统计可清理缓存总大小（内部 `cacheDir` + 外部 `externalCacheDir` + WebView 磁盘缓存）。 */
    @JvmStatic
    fun getTotalCacheSize(context: Context = AppManager.app): String {
        val appContext = context.applicationContext
        var cacheSize = FileUtils.getSize(appContext.cacheDir)
        if (FileUtils.isSDCardAlive()) {
            cacheSize += FileUtils.getSize(appContext.externalCacheDir)
        }
        cacheSize += getWebViewDiskCacheSize(appContext)
        return FileUtils.formatSize(cacheSize.toDouble())
    }

    /**
     * 按模块安全清理应用缓存（用于设置页“清除缓存”）：
     * 1. Coil 3 内存 + 磁盘缓存（通过官方 API 清空，不破坏 DiskLruCache journal）
     * 2. OkHttp HTTP 磁盘缓存（`Cache.evictAll()`）
     * 3. 阅读器正文磁盘缓存（原子轮转会话命名空间并删除旧目录）
     * 4. 分享临时图、`apk/` 目录、外部缓存目录与 `cacheDir` 下非托管杂项
     * 5. WebView 磁盘缓存（仅清磁盘缓存，保留 Cookie 与 WebStorage）
     */
    suspend fun clearAllCache(context: Context = AppManager.app) {
        val appContext = context.applicationContext
        withContext(Dispatchers.IO) {
            // 1. Coil 图片内存 + 磁盘缓存
            try {
                val loader = appContext.imageLoader
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
            } catch (e: Exception) {
                AppLogger.w("Clear Coil cache failed: ${e.message}", tag = TAG)
            }

            // 2. OkHttp HTTP 磁盘缓存
            try {
                RetrofitClient.getInstance(appContext).evictHttpCache()
            } catch (e: Exception) {
                AppLogger.w("Clear OkHttp cache failed: ${e.message}", tag = TAG)
            }

            // 3. 阅读器正文缓存（命名空间轮转 + 删除旧目录）
            try {
                WanArticleStore.rotateSessionNamespace(appContext)
                WanArticleStore.cleanupInactiveCacheDirectories(appContext)
            } catch (e: Exception) {
                AppLogger.w("Clear reader article cache failed: ${e.message}", tag = TAG)
            }

            // 4. 临时文件目录与历史遗留外部缓存
            FileUtils.deleteContents(File(appContext.cacheDir, SHARED_IMAGES_DIR))
            FileUtils.deleteContents(File(appContext.cacheDir, APK_CACHE_DIR))
            FileUtils.deleteContents(appContext.cacheDir, exceptNames = MANAGED_CACHE_DIRS)
            if (FileUtils.isSDCardAlive()) {
                FileUtils.deleteContents(appContext.externalCacheDir)
            }
        }

        // 5. WebView 磁盘缓存（必须在主线程调用；不清理 CookieManager 与 WebStorage）
        clearWebViewDiskCache(appContext)
    }

    private suspend fun clearWebViewDiskCache(appContext: Context) {
        withContext(Dispatchers.Main) {
            var webView: WebView? = null
            try {
                webView = WebView(appContext)
                webView.clearCache(true)
            } catch (t: Throwable) {
                AppLogger.w("Clear WebView disk cache skipped: ${t.message}", tag = TAG)
            } finally {
                try {
                    webView?.destroy()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun getWebViewDiskCacheSize(appContext: Context): Long {
        val defaultProfile = File(appContext.dataDir, "app_webview/Default")
        if (!defaultProfile.isDirectory) return 0L
        return FileUtils.getSize(File(defaultProfile, "Cache")) +
            FileUtils.getSize(File(defaultProfile, "Code Cache"))
    }

    private fun deleteLegacyRootApks(dir: File) {
        if (!dir.isDirectory) return
        dir.listFiles()?.forEach { file ->
            if (file.isFile && (file.name.endsWith(".apk", ignoreCase = true) ||
                    file.name.endsWith(".apk.part", ignoreCase = true))
            ) {
                file.delete()
            }
        }
    }
}
