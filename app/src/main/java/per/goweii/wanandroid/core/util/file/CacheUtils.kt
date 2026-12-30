package per.goweii.wanandroid.core.util.file

import per.goweii.wanandroid.app.runtime.AppManager

/**
 * 缓存辅助类（原 `CacheUtils.java` 的 Kotlin 化，保留 Java 静态调用兼容）。
 */
object CacheUtils {
    /** 获取系统默认缓存文件夹，优先返回 SD 卡中的缓存文件夹。 */
    @JvmStatic
    fun getCacheDir(): String {
        val cacheFile = if (FileUtils.isSDCardAlive()) AppManager.app.externalCacheDir else null
        return (cacheFile ?: AppManager.app.cacheDir).absolutePath
    }

    /** 获取系统默认缓存文件夹内的缓存大小。 */
    @JvmStatic
    fun getTotalCacheSize(): String {
        var cacheSize = FileUtils.getSize(AppManager.app.cacheDir)
        if (FileUtils.isSDCardAlive()) {
            cacheSize += FileUtils.getSize(AppManager.app.externalCacheDir)
        }
        return FileUtils.formatSize(cacheSize.toDouble())
    }

    /** 清除系统默认缓存文件夹内的缓存。 */
    @JvmStatic
    fun clearAllCache() {
        FileUtils.delete(AppManager.app.cacheDir)
        if (FileUtils.isSDCardAlive()) {
            FileUtils.delete(AppManager.app.externalCacheDir)
        }
    }
}
