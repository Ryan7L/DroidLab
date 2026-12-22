package com.crayon.web.reader.model

/**
 * 已由宿主抓取并解码为字符串的网页快照；核心阅读管线不负责网络请求。
 *
 * @property requestedUrl 初始请求地址（重定向前）。
 * @property finalUrl 最终响应地址（重定向后，作为站点匹配与相对链接解析基准）。
 */
data class FetchedPage(
    val requestedUrl: String,
    val finalUrl: String,
    val html: String,
    val contentType: String? = null,
    val charset: String? = null,
)
