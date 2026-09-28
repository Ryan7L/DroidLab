package com.ryan.wanandroid.common.utils

import com.franmontiel.persistentcookiejar.PersistentCookieJar
import com.franmontiel.persistentcookiejar.cache.SetCookieCache
import com.franmontiel.persistentcookiejar.persistence.SharedPrefsCookiePersistor
import com.ryan.dev.common.utils.AppManager
import com.ryan.wanandroid.core.network.NetworkConfig
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Cookie 工具类
 *
 * 提供从当前网络配置的 [com.franmontiel.persistentcookiejar.PersistentCookieJar] 中读取指定 URL 对应 Cookie 的能力。
 * 常用于需要手动拼接 Cookie 头（如 WebView 同步登态）的场景。
 */
object CookieHelper {

     val cookieJar: PersistentCookieJar by lazy {
        NetworkConfig.getInstance().cookieJar ?: PersistentCookieJar(
            SetCookieCache(), SharedPrefsCookiePersistor(AppManager.app)
        )
    }
    /**
     * 获取指定 URL 对应的 Cookie 列表
     *
     * @param url 目标请求地址，为空或格式非法时返回空列表
     * @return    匹配该 URL 的 Cookie 列表；未配置 CookieJar 或 URL 无效时返回空列表
     */
    @JvmStatic
    fun getCookieForUrl(url: String): List<Cookie> {
        if (url.isBlank()) return emptyList()

        // toHttpUrlOrNull() 比 toHttpUrl() 更安全，格式非法时返回 null 而非抛出异常
        val httpUrl = url.toHttpUrlOrNull() ?: return emptyList()
        return cookieJar.loadForRequest(httpUrl)
    }
}