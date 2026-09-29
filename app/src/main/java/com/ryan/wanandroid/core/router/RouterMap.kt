package com.ryan.wanandroid.core.router

import android.app.Activity
import android.content.Intent
import android.net.Uri
import com.ryan.wanandroid.common.utils.AppContextHolder
import com.ryan.wanandroid.common.utils.AppManager
import com.ryan.wanandroid.feature.mine.ui.activity.SettingActivity
import com.ryan.wanandroid.feature.home.ui.activity.UserPageActivity
import com.ryan.wanandroid.feature.main.ui.activity.ArticleListActivity
import com.ryan.wanandroid.feature.main.ui.activity.WebActivity
import com.ryan.wanandroid.feature.mine.ui.activity.AboutMeActivity

/**
 * 页面路由表：把一个"路径"映射到具体的 Activity，并负责拼装跳转 url / 发起跳转。
 *
 * 优化说明：
 * 1. 【重要 bug 修复】原 Java 版 `url(Param... param)` 里判断该拼 "?" 还是 "&" 的条件写反了：
 *      if (s.indexOf("?") != -1) s.append("?") else s.append("&")
 *    本意应该是"第一个参数前面拼 ?，后续参数前面拼 &"，但原逻辑恰好相反——
 *    已经有 "?" 了反而又拼一个 "?"，没有 "?" 的时候（也就是第一个参数）却拼了 "&"。
 *    实际效果是生成出类似 "wana://host/path&k1=v1?k2=v2" 这种错误的 url。
 *    这里已按正确逻辑重写：没有 "?" 就先拼 "?"（第一个参数），已经有了就拼 "&"（后续参数）。
 * 2. `NULL` 枚举值用来表示"未匹配到任何已知路径"，Java 里 path/clazz 都传 null，
 *    Kotlin 里对应地把 path/clazz 声明为可空类型 `String?` / `Class<out Activity>?`。
 * 3. `values()` 遍历查找换成 `entries.firstOrNull {}`，`checkScheme`（原代码里定义了但
 *    从未被调用的死代码）予以移除，减少无意义的维护成本。
 * 4. 跳转失败时原来是 `catch (Exception ignore)` 静默吞掉异常，这里保留同样的"尽力而为、
 *    失败不崩溃"语义，用 `runCatching {}` 表达。
 */
enum class RouterMap(
    private val path: String?,
    private val clazz: Class<out Activity>?
) {
    NULL(null, null),
    WEB("/main/web", WebActivity::class.java),
    USER_PAGE("/main/user_page", UserPageActivity::class.java),
    SETTING("/mine/setting", SettingActivity::class.java),
    ABOUT_ME("/mine/about_me", AboutMeActivity::class.java),
    ARTICLE_LIST("/main/article_list", ArticleListActivity::class.java);

    /** 该路由是否是一个真实存在的页面（区别于表示"未匹配到"的 NULL） */
    fun isExist(): Boolean = this != NULL

    fun isNull(): Boolean = this == NULL

    fun isWeb(): Boolean = this == WEB

    /** 该路由对应的完整 url（不带任何查询参数） */
    fun url(): String = Router.createUrlByPath(path)

    /** 该路由对应的完整 url，并拼接上给定的查询参数 */
    fun url(vararg params: Param): String = buildString {
        append(url())
        params.forEach { p ->
            // 已经拼过至少一个参数（出现过 "?"）就用 "&" 连接，否则说明是第一个参数，用 "?" 开头
            append(if (contains('?')) '&' else '?')
            append(p.key).append('=').append(p.value)
        }
    }

    /** 跳转到该路由对应的页面，可携带若干查询参数 */
    fun navigation(vararg params: Param) {
        navigation(url(*params))
    }

    /** 跳转到该路由对应的页面，url 会作为 extra 原样传给目标 Activity（供 [Router.getUriFrom] 取回） */
    internal fun navigation(url: String) {
        val targetClass = clazz ?: return
        runCatching {
            val context = AppManager.app
            val intent = Intent(context, targetClass).apply {
                putExtra(Router.PARAM_URL, url)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    companion object {
        /** 根据路径查找对应的路由，找不到返回 [NULL]（保证永远有返回值，不为 null） */
        fun from(path: String?): RouterMap {
            if (path.isNullOrEmpty()) return NULL
            return entries.firstOrNull { it.path == path } ?: NULL
        }

        /** 根据 Uri 的 path 部分查找对应的路由 */
        fun from(uri: Uri): RouterMap = from(uri.path)
    }
}