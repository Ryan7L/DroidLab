package per.goweii.wanandroid.core.network.cookie

import okhttp3.Cookie

/**
 * Cookie 持久化存储抽象接口。
 */
interface CookiePersistor {
    fun loadAll(): List<Cookie>
    fun saveAll(cookies: List<Cookie>)
    fun clear()
}
