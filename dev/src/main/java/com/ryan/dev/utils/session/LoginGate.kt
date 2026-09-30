package com.ryan.dev.utils.session

import android.content.Context

/**
 * 登录门禁：已登录直接放行，未登录拉起登录页。
 *
 * 通过 [loginStarter] 注入登录入口，本类不依赖任何 Activity。
 */
object LoginGate {

    /**
     * 拉起登录 UI。由 App 层在启动时注入（通常走快捷登录，失败回落密码登录）。
     *
     * ```
     * LoginGate.loginStarter = { ctx -> AuthActivity.startLogin(ctx) }
     * ```
     */
    var loginStarter: ((Context) -> Unit)? = null

    @JvmStatic
    fun requireLogin(context: Context): Boolean {
        if (UserSessionManager.get().isLoggedIn) return true
        openLogin(context)
        return false
    }

    @JvmStatic
    fun requireLogin(context: Context, onGranted: Runnable): Boolean {
        if (UserSessionManager.get().isLoggedIn) {
            onGranted.run()
            return true
        }
        openLogin(context)
        return false
    }

    private fun openLogin(context: Context) {
        val starter = loginStarter
        checkNotNull(starter) {
            "LoginGate.loginStarter 未初始化。请在 Application/Initializer 中注入登录入口。"
        }
        starter(context)
    }
}

/** Kotlin 侧调用：`context.requireLogin { ... }` */
fun Context.requireLogin(onGranted: (() -> Unit)? = null): Boolean {
    if (UserSessionManager.get().isLoggedIn) {
        onGranted?.invoke()
        return true
    }
    LoginGate.requireLogin(this)
    return false
}
