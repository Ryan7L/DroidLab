package com.ryan.dev.common.startup

import android.content.Context
import androidx.startup.Initializer
import com.ryan.dev.common.network.NetworkConfig
import com.ryan.dev.common.network.interceptor.TokenInterceptor
import com.ryan.dev.common.network.token.TokenManager
import com.ryan.dev.utils.session.LoginGate
import com.ryan.dev.utils.session.UserSessionManager
import com.ryan.wanandroid.common.utils.CookieHelper
import com.ryan.wanandroid.feature.login.ui.activity.AuthActivity
import com.ryan.wanandroid.http.WanCache
import okhttp3.logging.HttpLoggingInterceptor

/**
 * App Startup：初始化 [NetworkConfig] 与登录会话兼容层。
 *
 * 依赖 [AppManagerInitializer]，确保 Application 引用就绪后再配置网络。
 * 包含 Cookie 持久化、Token 管理、拦截器、双网络栈 Cookie 清理、登录入口注入。
 */
class NetworkConfigInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        val tokenManager = TokenManager(context)
        NetworkConfig.init {
            cookieJar(
                com.ryan.dev.common.network.cookie.PersistentCookieJar(
                    com.ryan.dev.common.network.cookie.SharedPrefsCookiePersistor(
                        context
                    )
                )
            )
            tokenManager(tokenManager)
            addInterceptor(TokenInterceptor(tokenManager) {
                "v2.jinrishici.com" withHeader "X-User-Token" named "poetry"
            })
            logLevel(HttpLoggingInterceptor.Level.BODY)
            debug(true)
        }
        WanCache.init()
        registerLogoutCleaners()
        initLoginGate()
    }

    /**
     * 登出时同时清理两套网络栈的 Cookie。
     *
     * TODO: wanandroid/http（RxHttp / CookieHelper）与 dev/common/network 各有一套
     *       PersistentCookieJar，会话 Cookie 可能落在任意一套。网络栈合并后
     *       删除 CookieHelper 分支，只保留 NetworkConfig.cookieJar。
     */
    private fun registerLogoutCleaners() {
        val session = UserSessionManager.get()
        // 新栈：dev/common/network
        session.registerLogoutCleaner {
            NetworkConfig.getInstance().cookieJar?.clear()
        }
        // 旧栈：wanandroid/http（RxHttp + CookieHelper），兼容期保留
        // TODO: 网络栈合并后删除此分支
        session.registerLogoutCleaner {
            CookieHelper.cookieJar.clear()
        }
    }

    /** 注入登录入口。 */
    private fun initLoginGate() {
        LoginGate.loginStarter = { ctx ->
            AuthActivity.startLogin(ctx)
        }
    }

    override fun dependencies(): List<Class<out Initializer<*>>> =
        listOf(AppManagerInitializer::class.java)
}
