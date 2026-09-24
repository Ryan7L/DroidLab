package com.ryan.dev.common.startup

import android.content.Context
import androidx.startup.Initializer
import com.franmontiel.persistentcookiejar.cache.SetCookieCache
import com.ryan.dev.common.network.NetworkConfig
import com.ryan.dev.common.network.interceptor.TokenInterceptor
import com.ryan.dev.common.network.token.TokenManager
import okhttp3.logging.HttpLoggingInterceptor

/**
 * App Startup：初始化 [NetworkConfig]
 *
 * 依赖 [AppManagerInitializer]，确保 Application 引用就绪后再配置网络。
 * 包含 Cookie 持久化、Token 管理、拦截器等全局网络配置。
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
        
//        com.ryan.wanandroid.core.network.NetworkConfig.init {
//            cookieJar(
//                com.franmontiel.persistentcookiejar.PersistentCookieJar(
//                    SetCookieCache(),
//                    com.franmontiel.persistentcookiejar.persistence.SharedPrefsCookiePersistor(
//                        context
//                    )
//                )
//            )
//            logLevel(HttpLoggingInterceptor.Level.BASIC)
//        }
    }
    
    override fun dependencies(): List<Class<out Initializer<*>>> =
        listOf(AppManagerInitializer::class.java)
}
