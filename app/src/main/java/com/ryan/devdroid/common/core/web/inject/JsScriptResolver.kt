package com.ryan.devdroid.common.core.web.inject

import com.ryan.devdroid.common.core.web.cache.Cache
import com.ryan.devdroid.common.core.web.dispatch.RequestScope
import com.ryan.devdroid.common.core.web.fetch.TextFetcher
import com.ryan.devdroid.common.core.web.model.WebRequestContext

/**
 * JS 脚本解析器：把规则的 payload 解析成最终可执行的"纯 JS 字符串"。
 *
 * 远端脚本需要缓存（否则每次注入都拉一次网络）。
 */
class JsScriptResolver(
    private val remoteScriptCache: Cache<String, String>,
    private val remoteFetcher: TextFetcher,
) {
    /**
     * 将规则解析为可执行脚本字符串。
     * @return 返回 null 表示脚本不可用（例如远端拉取失败）
     */
    fun resolve(rule: JsInjectionRule, requestContext: WebRequestContext, scope: RequestScope): String? {
        return when (val payload = rule.payload) {
            is JsPayload.Inline -> payload.script
            is JsPayload.Remote -> {
                val key = buildRemoteCacheKey(rule, payload.url)
                remoteScriptCache.get(key)?.let { return it }
                val remoteContext = requestContext.copy(url = payload.url, method = "GET")
                val script = remoteFetcher.fetch(remoteContext, scope) ?: return null
                remoteScriptCache.put(key, script)
                script
            }
        }
    }

    private fun buildRemoteCacheKey(rule: JsInjectionRule, url: String): String {
        val ruleVersion = rule.version
        return if (ruleVersion.isNullOrBlank()) url else "$url#v=$ruleVersion"
    }
}
