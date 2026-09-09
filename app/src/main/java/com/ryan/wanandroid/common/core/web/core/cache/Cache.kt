package com.ryan.wanandroid.common.core.web.core.cache

/**
 * 通用缓存接口。
 *
 * 约定：
 * - get/put 必须是线程安全的（shouldInterceptRequest 并发触发）；
 * - key 建议使用 URL 或规则 ID + 版本号等稳定标识；
 * - 失败返回 null，不抛异常给上层。
 */
interface Cache<K, V> {
    fun get(key: K): V?
    fun put(key: K, value: V)
    fun invalidate(key: K) {}
    fun clear() {}
}

/**
 * 两级缓存：Memory → Disk。
 *
 * 用途：CSS 文本缓存、JS 远端脚本内容缓存等。
 */
class TwoLevelCache<K, V>(
    private val memory: Cache<K, V>,
    private val disk: Cache<K, V>,
) : Cache<K, V> {
    override fun get(key: K): V? = memory.get(key) ?: disk.get(key)?.also { memory.put(key, it) }
    override fun put(key: K, value: V) {
        memory.put(key, value)
        disk.put(key, value)
    }
    override fun invalidate(key: K) {
        memory.invalidate(key)
        disk.invalidate(key)
    }
    override fun clear() {
        memory.clear()
        disk.clear()
    }
}
