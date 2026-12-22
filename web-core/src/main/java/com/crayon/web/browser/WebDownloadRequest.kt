package com.crayon.web.browser

/**
 * WebView 触发文件下载时回调给宿主的请求快照。
 *
 * @property contentLength 服务端声明的字节长度；未知时通常为 `-1`。
 */
data class WebDownloadRequest(
    val url: String,
    val userAgent: String?,
    val contentDisposition: String?,
    val mimeType: String?,
    val contentLength: Long,
)
