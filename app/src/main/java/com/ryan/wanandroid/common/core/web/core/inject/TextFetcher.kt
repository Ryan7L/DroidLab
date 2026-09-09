package com.ryan.wanandroid.common.core.web.core.inject

import com.ryan.wanandroid.common.core.web.core.RequestScope
import com.ryan.wanandroid.common.core.web.core.cache.Cache
import com.ryan.wanandroid.common.core.web.core.model.WebRequestContext

/**
 * 文本抓取器：只负责"拿原始文本"，不负责缓存。
 * 超时策略由实现负责；失败返回 null。
 */
fun interface TextFetcher {
    fun fetch(requestContext: WebRequestContext, scope: RequestScope): String?
}

/**
 * 文本来源：负责对外提供"可用的文本"，通常组合 Cache + Fetcher。
 */
fun interface TextSource {
    fun get(requestContext: WebRequestContext, scope: RequestScope): String?
}

/**
 * 带缓存的文本来源：Cache miss 才回源 fetch，并将结果写回 cache。
 * 缓存 key 默认用 requestContext.url，可通过 [cacheKeyExtractor] 自定义。
 */
class CachedTextSource(
    private val cache: Cache<String, String>,
    private val fetcher: TextFetcher,
    private val cacheKeyExtractor: (WebRequestContext) -> String = { it.url },
) : TextSource {
    override fun get(requestContext: WebRequestContext, scope: RequestScope): String? {
        val key = cacheKeyExtractor(requestContext)
        cache.get(key)?.let { return it }
        val text = fetcher.fetch(requestContext, scope) ?: return null
        cache.put(key, text)
        return text
    }
}
