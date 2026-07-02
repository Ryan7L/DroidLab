package com.ryan.devdroid.common.core.router

import android.content.Intent
import android.net.Uri
import com.ryan.wanandroid.utils.LogUtils

/**
 * 全局路由中枢：负责"自定义 scheme 的路由 URL" 和 "具体页面跳转" 之间的转换。
 *
 * 优化说明：
 * - 这是一个只有静态方法、没有实例状态的工具类，Java 里必须写一堆 `static`，
 *   Kotlin 直接用 `object` 表达"全局唯一、无状态"的语义，不再需要 `static` 关键字。
 * - `createUrlByPath` 用 `buildString {}` 替代手动 `StringBuilder().append()`，
 *   是一个表达式，可以直接作为函数体返回。
 * - `checkScheme` 在原 Java 代码里其实是"写了但没被用到"的私有方法（死代码），
 *   这里直接删除，减少无意义的维护负担。如果未来真的需要校验 scheme，再加回来即可。
 */
object Router {
    const val SCHEME = "wana"
    const val HOST = "www.wanandroid.com"

    internal const val PARAM_URL = "ROUTER_URL"

    /** 根据一个相对路径，拼出完整的自定义 scheme 路由地址，例如 "/mine/setting" -> "wana://www.wanandroid.com/mine/setting" */
    fun createUrlByPath(path: String?): String = buildString {
        append(SCHEME)
        append("://")
        append(HOST)
        if (!path.isNullOrEmpty()) {
            if (!path.startsWith("/")) append("/")
            append(path)
        }
    }

    /**
     * 路由到指定 url：
     * 1. 如果 host 匹配本 App（wana://www.wanandroid.com/...），按 path 找到对应页面直接跳转；
     * 2. 找不到对应页面，但 url 本身是合法的 http/https 链接，退化为用内置 WebView 打开；
     * 3. host 完全不匹配（既不是自家 scheme 也不是 http/https），忽略。
     */
    fun routeTo(url: String?) {
        LogUtils.d("Router", "url=$url")
        if (url == null) return

        val uri = Uri.parse(url)
        if (checkHost(uri)) {
            val routerMap = RouterMap.from(uri)
            if (routerMap.isExist()) {
                routerMap.navigation(url)
            } else if (isHttpOrHttps(uri)) {
                RouterMap.WEB.navigation(url)
            }
        } else if (isHttpOrHttps(uri)) {
            RouterMap.WEB.navigation(url)
        }
    }

    /** 从跳转 Intent 里取出当初传入的原始路由 url（对应 [RouterMap.navigation] 里塞进去的 extra） */
    fun getUriFrom(intent: Intent): Uri? {
        val url = intent.getStringExtra(PARAM_URL)
        return if (url.isNullOrEmpty()) null else Uri.parse(url)
    }

    private fun checkHost(uri: Uri): Boolean = uri.host == HOST

    private fun isHttpOrHttps(uri: Uri): Boolean = uri.scheme == "http" || uri.scheme == "https"
}