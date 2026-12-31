package per.goweii.wanandroid.core.web.policy

import java.net.URI

/**
 * App 层统一的网页逻辑身份 URL 比较工具（纯 JVM 实现，便于单元测试与多处策略复用）。
 *
 * - 忽略 `http`/`https` 协议升级、域名大小写与 `www.` 前缀差异、路径末尾 `/` 以及 `#fragment` 锚点；
 * - 严格保留路径大小写与查询参数，避免不同文章被误判为同一页面。
 */
object UrlIdentity {
    
    fun isSameLogicalUrl(first: String, second: String): Boolean {
        val a = first.trim()
        val b = second.trim()
        if (a.isEmpty() || b.isEmpty()) return false
        if (a == b) return true
        val keyA = canonicalKey(a) ?: return false
        val keyB = canonicalKey(b) ?: return false
        return keyA == keyB
    }
    
    private fun canonicalKey(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host =
            uri.host?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotEmpty() } ?: return null
        val port = uri.port.takeIf { it > 0 && it != 80 && it != 443 }?.let { ":$it" }.orEmpty()
        val path = uri.rawPath.orEmpty().trimEnd('/')
        val query = uri.rawQuery?.let { "?$it" }.orEmpty()
        return "$host$port$path$query"
    }
}
