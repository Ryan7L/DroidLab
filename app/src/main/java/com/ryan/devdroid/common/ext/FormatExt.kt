package com.ryan.devdroid.common.ext

/**
 * 将字节大小格式化为易读的字符串（KB、MB、GB、TB）。
 *
 * 采用 1024 进制，并保留两位小数（四舍五入）。
 *
 * 示例：
 * ```
 * 0L.formatFileSize()          // 0KB
 * 1024L.formatFileSize()       // 1.00KB
 * 1048576L.formatFileSize()    // 1.00MB
 * ```
 *
 * @receiver 文件大小（单位：Byte）
 * @return 格式化后的字符串。
 */
fun Long.formatFileSize(): String {
    val kiloByte = this / 1024.0
    if (kiloByte < 1) {
        return "0KB"
    }
    
    val megaByte = kiloByte / 1024
    if (megaByte < 1) {
        return "%.2fKB".format(kiloByte)
    }
    
    val gigaByte = megaByte / 1024
    if (gigaByte < 1) {
        return "%.2fMB".format(megaByte)
    }
    
    val teraByte = gigaByte / 1024
    if (teraByte < 1) {
        return "%.2fGB".format(gigaByte)
    }
    
    return "%.2fTB".format(teraByte)
}