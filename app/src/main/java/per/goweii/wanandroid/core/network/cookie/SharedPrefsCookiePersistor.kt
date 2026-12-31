package per.goweii.wanandroid.core.network.cookie

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.storage.SharedPrefsStore

/**
 * 基于 [SharedPrefsStore] + `kotlinx.serialization` JSON 的 Cookie 持久化实现。
 *
 * 相比字符串分隔符拼接：
 * - 完整支持 Cookie value 中包含 `|` 等任意特殊字符；
 * - 正确区分 OkHttp 的 `hostOnlyDomain` 与 `domain` 语义；
 * - 全部 Cookie 以单个 JSON 数组原子写入，避免 `clear + put` 过程中进程被杀导致登录态丢失。
 */
class SharedPrefsCookiePersistor(
    context: Context,
) : CookiePersistor {
    
    private val prefs = SharedPrefsStore(context.applicationContext, PREFS_NAME)
    
    override fun loadAll(): List<Cookie> {
        val rawJson = prefs.getStringOrNull(KEY_COOKIES) ?: return emptyList()
        val storedList = runCatching {
            cookieJson.decodeFromString<List<StoredCookie>>(rawJson)
        }.onFailure { throwable ->
            AppLogger.w("反序列化持久化 Cookie 失败，已忽略损坏数据", throwable, tag = TAG)
        }.getOrNull() ?: return emptyList()
        
        return storedList.mapNotNull { stored ->
            runCatching { stored.toOkHttpCookie() }
                .onFailure { throwable ->
                    AppLogger.w("还原单条 Cookie 失败: ${stored.name}", throwable, tag = TAG)
                }
                .getOrNull()
        }
    }
    
    override fun saveAll(cookies: List<Cookie>) {
        if (cookies.isEmpty()) {
            prefs.remove(KEY_COOKIES)
            return
        }
        val serializedCookies = cookies.map(StoredCookie::fromOkHttpCookie)
        val jsonString = cookieJson.encodeToString(serializedCookies)
        prefs.putString(KEY_COOKIES, jsonString)
    }
    
    override fun clear() {
        prefs.clear()
    }
    
    @Serializable
    internal data class StoredCookie(
        val name: String,
        val value: String,
        val expiresAt: Long,
        val domain: String,
        val path: String,
        val secure: Boolean,
        val httpOnly: Boolean,
        val hostOnly: Boolean,
        val persistent: Boolean,
    ) {
        fun toOkHttpCookie(): Cookie = Cookie.Builder().apply {
            name(name)
            value(value)
            path(path)
            if (hostOnly) {
                hostOnlyDomain(domain)
            } else {
                domain(domain)
            }
            // OkHttp Cookie.Builder 调用 expiresAt() 会自动将 persistent 置为 true，会话 Cookie 需跳过
            if (persistent) {
                expiresAt(expiresAt)
            }
            if (secure) secure()
            if (httpOnly) httpOnly()
        }.build()
        
        companion object {
            fun fromOkHttpCookie(cookie: Cookie): StoredCookie = StoredCookie(
                name = cookie.name,
                value = cookie.value,
                expiresAt = cookie.expiresAt,
                domain = cookie.domain,
                path = cookie.path,
                secure = cookie.secure,
                httpOnly = cookie.httpOnly,
                hostOnly = cookie.hostOnly,
                persistent = cookie.persistent,
            )
        }
    }
    
    companion object {
        private const val TAG = "SharedPrefsCookiePersistor"
        private const val PREFS_NAME = "okhttp_cookies"
        private const val KEY_COOKIES = "persisted_cookies_json"
        
        private val cookieJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
    }
}
