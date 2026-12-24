package per.goweii.wanandroid.core.network.cookie

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * 支持内存缓存与磁盘持久化的 [CookieJar] 实现。
 *
 * 优化要点：
 * - [loadForRequest] 仅在实际清理了过期 Cookie 时才触发落盘，避免每次请求重复写磁盘。
 * - [saveFromResponse] 收到已过期 Cookie（如服务端退出登录下发过期指令）时直接移除旧值并同步磁盘。
 * - 默认遵循 RFC 6265，仅将 `persistent == true` 的 Cookie 持久化到磁盘；会话级 Cookie 仅驻留内存。
 *
 * @param persistor             Cookie 持久化实现
 * @param persistSessionCookies 是否将非持久化的会话 Cookie 一并写入磁盘，默认 false
 */
class PersistentCookieJar(
    private val persistor: CookiePersistor,
    private val persistSessionCookies: Boolean = false,
) : CookieJar {

    private val cookieCache: MutableSet<Cookie> = ConcurrentHashMap.newKeySet<Cookie>().apply {
        val nowMillis = System.currentTimeMillis()
        addAll(persistor.loadAll().filter { it.expiresAt >= nowMillis })
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val nowMillis = System.currentTimeMillis()
        val matchedCookies = mutableListOf<Cookie>()
        var hasRemovedExpired = false

        val iterator = cookieCache.iterator()
        while (iterator.hasNext()) {
            val cookie = iterator.next()
            if (cookie.expiresAt < nowMillis) {
                iterator.remove()
                hasRemovedExpired = true
                continue
            }
            if (cookie.matches(url)) {
                matchedCookies.add(cookie)
            }
        }

        if (hasRemovedExpired) {
            persist(nowMillis)
        }
        return matchedCookies
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return

        val nowMillis = System.currentTimeMillis()
        cookies.forEach { incoming ->
            // 先按 (name, domain, path) 移除旧条目，兼顾同名覆盖与服务端下发过期 Cookie 删旧的场景
            cookieCache.removeAll { existing ->
                existing.name == incoming.name &&
                    existing.domain == incoming.domain &&
                    existing.path == incoming.path
            }
            if (incoming.expiresAt >= nowMillis) {
                cookieCache.add(incoming)
            }
        }
        persist(nowMillis)
    }

    /**
     * 获取指定 URL 匹配且未过期的全部 Cookie（同时自动清理已过期项）。
     */
    fun getCookiesFor(url: HttpUrl): List<Cookie> = loadForRequest(url)

    /**
     * 判断指定 URL 是否持有指定名称的有效（未过期且非空）Cookie。
     */
    fun hasValidCookie(url: HttpUrl, name: String): Boolean =
        loadForRequest(url).any { it.name == name && it.value.isNotBlank() }

    /**
     * 清空内存及磁盘中的全部 Cookie（如用户退出登录）。
     */
    fun clear() {
        cookieCache.clear()
        persistor.clear()
    }

    private fun persist(nowMillis: Long = System.currentTimeMillis()) {
        val persistableCookies = cookieCache.filter { cookie ->
            cookie.expiresAt >= nowMillis && (persistSessionCookies || cookie.persistent)
        }
        persistor.saveAll(persistableCookies)
    }
}
