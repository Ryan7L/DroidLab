// CacheUriExt.kt
package com.ryan.devdroid.common.core.web.cache

import android.net.Uri

/**
 * 从 Uri 的最后一段路径中解析文件扩展名，取不到返回 null。
 * ResCacheManager 与 ImageCacheManager 原先各自复制了一份同样的逻辑，抽到这里共用。
 */
internal fun Uri.fileExtensionOrNull(): String? {
    val lastSegment = lastPathSegment ?: return null
    val dotIndex = lastSegment.lastIndexOf('.')
    if (dotIndex == -1) return null
    return lastSegment.substring(dotIndex + 1).takeIf { it.isNotBlank() }
}