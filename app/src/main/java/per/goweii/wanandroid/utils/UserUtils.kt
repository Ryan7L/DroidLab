package per.goweii.wanandroid.utils

import android.content.Context
import per.goweii.wanandroid.auth.AuthManager
import per.goweii.wanandroid.feature.login.activity.AuthActivity

/**
 * 轻量登录态门面（直接代理 [AuthManager]，替代旧 Gson + SP 缓存的 `UserUtils.java`）。
 */
class UserUtils private constructor() {

    fun isLogin(): Boolean = runCatching { AuthManager.getInstance().isLoggedIn }.getOrDefault(false)

    fun getWanId(): Int = runCatching { AuthManager.getInstance().currentUser?.id ?: 0 }.getOrDefault(0)

    fun doIfLogin(context: Context): Boolean {
        if (isLogin()) return true
        AuthActivity.startQuickLogin(context)
        return false
    }

    companion object {
        private val INSTANCE = UserUtils()

        @JvmStatic
        fun getInstance(): UserUtils = INSTANCE
    }
}
