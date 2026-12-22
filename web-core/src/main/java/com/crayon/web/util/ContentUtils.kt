package com.crayon.web.util

import java.net.URI
import java.security.MessageDigest
import java.util.Locale

/**
 * 纯 JVM URL 校验、域名匹配、HTML 转义与正文元信息清洗工具。
 */
object ContentUtils {

    private val HTTP_SCHEMES = setOf("http", "https")
    private val ALLOWED_LINK_SCHEMES = setOf("http", "https", "mailto", "tel")
    private val WHITESPACE_PATTERN = Regex("\\s+")
    private val DATE_LIKE_PATTERN = Regex(
        "\\d{4}\\s*[-/.年]\\s*\\d{1,2}\\s*[-/.月]\\s*\\d{1,2}日?" +
            "(?:[ T]\\d{1,2}:\\d{2}(?::\\d{2})?)?",
    )

    fun isHttpUrl(raw: String?): Boolean = schemeOf(raw) in HTTP_SCHEMES

    fun isHttpOrHttps(raw: String?): Boolean = isHttpUrl(raw)

    /** 判断链接协议是否允许保留在阅读页正文中（`http`/`https`/`mailto`/`tel`）。 */
    fun isAllowedLinkUrl(raw: String?): Boolean = schemeOf(raw) in ALLOWED_LINK_SCHEMES

    /** 解析 URL 的小写 scheme；语法非法或缺失时返回 `null`。 */
    fun schemeOf(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return runCatching { URI(raw.trim()).scheme?.lowercase(Locale.ROOT) }.getOrNull()
    }

    /** 解析 URL 的小写 host；语法非法或为空时返回 `null`。 */
    fun hostOf(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return runCatching { URI(raw.trim()).host?.lowercase(Locale.ROOT) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    /** 计算 UTF-8 字符串的小写 SHA-256 十六进制摘要（64 字符）。 */
    fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val unsignedByte = byte.toInt() and 0xFF
                if (unsignedByte < 0x10) append('0')
                append(unsignedByte.toString(16))
            }
        }
    }

    /** 转义 HTML 特殊字符（`& < > " '`），防止标题或元信息注入模板标记。 */
    fun escapeHtml(value: String): String = buildString(value.length + 16) {
        for (char in value) {
            when (char) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(char)
            }
        }
    }

    /** 将连续空白符折叠为单个空格并去除首尾空白。 */
    fun collapseWhitespace(value: String): String =
        value.replace(WHITESPACE_PATTERN, " ").trim()

    /**
     * 从站点拼接文本中提取首个日期时间片段（兼容“已于 2026-08-21 11:42:18 修改”等混合文案）。
     */
    fun extractDateText(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return DATE_LIKE_PATTERN.find(trimmed)?.value
            ?.replace(WHITESPACE_PATTERN, " ")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    /** 规范化域名：去空白、转小写并剥离前导 `www.`。 */
    fun normalizeHost(raw: String?): String? = raw
        ?.trim()
        ?.lowercase(Locale.ROOT)
        ?.removePrefix("www.")
        ?.takeIf { it.isNotBlank() }

    /** 判断 [host] 与 [domain] 是否精确相等或其子域名（点分隔后缀匹配，防部分串误匹配）。 */
    fun hostMatches(host: String?, domain: String): Boolean {
        val normalizedHost = normalizeHost(host) ?: return false
        val normalizedDomain = normalizeHost(domain) ?: return false
        return normalizedHost == normalizedDomain || normalizedHost.endsWith(".$normalizedDomain")
    }
}
