package com.crayon.droidlab.common.network.cookie

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

class PersistentCookieJar(
    private val persistor: CookiePersistor
) : CookieJar {

    private val cache: MutableSet<Cookie> = HashSet(persistor.loadAll())

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val iterator = cache.iterator()
        val matched = mutableListOf<Cookie>()

        while (iterator.hasNext()) {
            val cookie = iterator.next()
            if (cookie.expiresAt < System.currentTimeMillis()) {
                iterator.remove()
                continue
            }
            if (cookie.matches(url)) {
                matched.add(cookie)
            }
        }
        persist()
        return matched
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { cookie ->
            cache.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
            cache.add(cookie)
        }
        persist()
    }

    fun clear() {
        cache.clear()
        persistor.clear()
    }

    private fun persist() {
        persistor.saveAll(cache.toList())
    }
}
