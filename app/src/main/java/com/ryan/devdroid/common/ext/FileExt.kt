package com.ryan.devdroid.common.ext

import java.io.File

/**
 * 递归删除当前目录下的所有文件和子目录，但保留指定名称的文件或目录。
 *
 * 注意：
 * - 仅保留名称完全等于 [except] 的文件或目录。
 * - 被保留的目录及其所有子内容都不会被删除。
 * - 当前 [File] 对象本身不会被删除，只会删除其内部内容。
 *
 * 例如：
 * ```
 * cache/
 * ├── .nomedia
 * ├── a.txt
 * └── images/
 *     └── b.png
 *
 * cacheDir.deleteChildrenExcept(".nomedia")
 * ```
 *
 * 删除后：
 * ```
 * cache/
 * └── .nomedia
 * ```
 *
 * @param except 需要保留的文件或目录名称，为 `null` 时删除所有内容。
 */
fun File.deleteChildrenExcept(except: String? = null) {
    if (isDirectory) {
        listFiles()?.forEach { child ->
            if (child.name != except) {
                child.deleteChildrenExcept(except)
            }
        }
    } else {
        if (name != except) {
            delete()
        }
    }
}
/**
 * 递归删除当前文件或目录。
 *
 * 如果当前对象是目录，会先递归删除其所有子文件和子目录，
 * 然后再删除目录本身。
 *
 * @return 删除成功返回 `true`；删除失败或部分文件删除失败返回 `false`。
 */
fun File?.deleteRecursivelySafely(): Boolean {
    if (this == null) {
        return false
    }
    
    if (isDirectory) {
        listFiles()?.forEach { child ->
            if (!child.deleteRecursivelySafely()) {
                return false
            }
        }
    }
    return delete()
}

/**
 * 递归计算当前目录（或文件）的总大小，单位：字节（Byte）。
 *
 * 如果当前对象是文件，则直接返回文件大小；
 * 如果是目录，则递归统计所有子文件和子目录的大小。
 *
 * 发生异常（如权限不足、文件不存在等）时返回当前已统计的大小。
 *
 * @return 文件或目录的总大小，单位为 Byte。
 */
fun File.getSize(): Long {
    if (isFile) {
        return length()
    }
    
    return try {
        listFiles()?.sumOf { child ->
            if (child.isDirectory) {
                child.getSize()
            } else {
                child.length()
            }
        } ?: 0L
    } catch (_: Exception) {
        0L
    }
}




