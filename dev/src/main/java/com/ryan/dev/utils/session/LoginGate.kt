package com.ryan.dev.utils.session

import android.content.Context
import com.ryan.wanandroid.feature.login.ui.activity.AuthActivity

/**
 * 登录门禁：已登录直接放行，未登录拉起登录页。
 */
object LoginGate {

    @JvmStatic
    fun requireLogin(context: Context): Boolean {
        if (UserSessionManager.get().isLoggedIn) return true
        AuthActivity.startQuickLogin(context)
        return false
    }

    @JvmStatic
    fun requireLogin(context: Context, onGranted: Runnable): Boolean {
        if (UserSessionManager.get().isLoggedIn) {
            onGranted.run()
            return true
        }
        AuthActivity.startQuickLogin(context)
        return false
    }
}

/** Kotlin 侧调用：`context.requireLogin { ... }` */
fun Context.requireLogin(onGranted: (() -> Unit)? = null): Boolean {
    if (UserSessionManager.get().isLoggedIn) {
        onGranted?.invoke()
        return true
    }
    AuthActivity.startQuickLogin(this)
    return false
}
