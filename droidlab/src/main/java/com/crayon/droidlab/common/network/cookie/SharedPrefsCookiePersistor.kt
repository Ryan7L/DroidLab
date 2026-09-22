package com.crayon.droidlab.common.network.cookie

import android.content.Context
import android.content.SharedPreferences
import okhttp3.Cookie
import androidx.core.content.edit

class SharedPrefsCookiePersistor(context: Context) : CookiePersistor {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("okhttp_cookies", Context.MODE_PRIVATE)

    override fun loadAll(): List<Cookie> {
        return prefs.all.mapNotNull { (_, value) ->
            runCatching { deserializeCookie(value as String) }.getOrNull()
        }
    }

    override fun saveAll(cookies: List<Cookie>) {
        prefs.edit().apply {
            clear()
            cookies.forEachIndexed { index, cookie ->
                putString(index.toString(), serializeCookie(cookie))
            }
            apply()
        }
    }

    override fun clear() {
        prefs.edit { clear() }
    }

    companion object {
        private const val SEPARATOR = "|"

        fun serializeCookie(cookie: Cookie): String {
            return buildString {
                append(cookie.name).append(SEPARATOR)
                append(cookie.value).append(SEPARATOR)
                append(cookie.expiresAt).append(SEPARATOR)
                append(cookie.domain).append(SEPARATOR)
                append(cookie.path).append(SEPARATOR)
                append(cookie.secure).append(SEPARATOR)
                append(cookie.httpOnly).append(SEPARATOR)
                append(cookie.hostOnly).append(SEPARATOR)
                append(cookie.persistent)
            }
        }

        fun deserializeCookie(serialized: String): Cookie {
            val parts = serialized.split(SEPARATOR)
            val builder = Cookie.Builder().apply {
                // domain(hostOnly) 为 OkHttp 5 内部私有方法，host-only 由 domain 前缀隐式决定：
                // 不以 '.' 开头 → host-only，以 '.' 开头 → 非 host-only
                domain(parts[3])
                path(parts[4])
                name(parts[0])
                value(parts[1])
                expiresAt(parts[2].toLong())
                if (parts[5].toBoolean()) secure()
                if (parts[6].toBoolean()) httpOnly()
            }
            return builder.build()
        }
    }
}
