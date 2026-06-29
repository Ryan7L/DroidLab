package com.ryan.devdroid.common.ext

import android.content.Context
import android.os.Environment
import java.io.File



/**
 * 判断外部存储是否已挂载且可读写。
 *
 * 注意：
 * - 这里的“外部存储”不一定是真实的物理 SD 卡，
 *   在现代 Android 设备上通常对应 `/storage/emulated/0`。
 * - 推荐仅用于需要访问共享存储时的状态检查。
 */
private fun isExternalStorageWritable(): Boolean {
    return Environment.MEDIA_MOUNTED == Environment.getExternalStorageState()
}

/**
 * 获取应用首选的缓存目录。
 *
 * 优先返回外部缓存目录（[Context.externalCacheDir]），
 * 当外部存储不可用时自动回退到内部缓存目录（[Context.cacheDir]）。
 *
 * 返回的目录属于应用私有目录：
 * - 卸载应用后会自动删除。
 * - 无需额外存储权限。
 * - 系统可能在存储空间不足时清理缓存内容。
 *
 * 示例：
 * ```
 * val imageFile = File(context.cacheDirectory, "avatar.png")
 * ```
 */
val Context.cacheDirectory: File
    get() = if (isExternalStorageWritable()) {
        externalCacheDir ?: cacheDir
    } else {
        cacheDir
    }

/**
 * 获取应用内部文件目录。
 *
 * 对应：
 * ```
 * /data/data/<package>/files
 * ```
 *
 * 特点：
 * - 仅当前应用可访问。
 * - 卸载应用后自动删除。
 * - 不会被系统自动清理。
 * - 适合存储用户数据、配置文件和持久化内容。
 */
val Context.filesDirectory: File
    get() = filesDir

/**
 * 获取缓存目录总大小，并格式化为可读字符串。
 *
 * 例如：
 * ```
 * 512B
 * 1.25KB
 * 15.80MB
 * 2.31GB
 * ```
 *
 * @return 格式化后的缓存大小字符串。
 */
fun Context.getCacheDirSize(): String {
    return cacheDirectory.getSize().formatFileSize()
}

/**
 * 清空应用缓存目录。
 *
 * 会递归删除 [cacheDirectory] 下的所有文件和子目录。
 *
 * 注意：
 * - 不会影响 [filesDirectory] 中的持久化数据。
 * - 删除后，缓存目录会在后续访问时由系统自动重新创建。
 * - 建议在后台线程执行，避免阻塞主线程。
 */
fun Context.clearCacheDir() {
    cacheDirectory.deleteRecursively()
}