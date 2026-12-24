package per.goweii.wanandroid.core.util.file

import per.goweii.wanandroid.core.util.Utils

/**
 * 缓存辅助类（原 `CacheUtils.java` 的 Kotlin 化，保留 Java 静态调用兼容）。
 */
object CacheUtils {
    /** 获取系统默认缓存文件夹，优先返回 SD 卡中的缓存文件夹。 */
    @JvmStatic
    fun getCacheDir(): String {
        val cacheFile = if (FileUtils.isSDCardAlive()) Utils.getAppContext().externalCacheDir else null
        return (cacheFile ?: Utils.getAppContext().cacheDir).absolutePath
    }

    @JvmStatic
    fun getFilesDir(): String = Utils.getAppContext().filesDir.absolutePath

    /** 获取系统默认缓存文件夹内的缓存大小。 */
    @JvmStatic
    fun getTotalCacheSize(): String {
        var cacheSize = FileUtils.getSize(Utils.getAppContext().cacheDir)
        if (FileUtils.isSDCardAlive()) {
            cacheSize += FileUtils.getSize(Utils.getAppContext().externalCacheDir)
        }
        return FileUtils.formatSize(cacheSize.toDouble())
    }

    /** 清除系统默认缓存文件夹内的缓存。 */
    @JvmStatic
    fun clearAllCache() {
        FileUtils.delete(Utils.getAppContext().cacheDir)
        if (FileUtils.isSDCardAlive()) {
            FileUtils.delete(Utils.getAppContext().externalCacheDir)
        }
    }
}
