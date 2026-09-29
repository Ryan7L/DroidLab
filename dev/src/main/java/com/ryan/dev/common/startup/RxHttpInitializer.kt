package com.ryan.dev.common.startup

import android.content.Context
import androidx.startup.Initializer
import com.franmontiel.persistentcookiejar.cache.SetCookieCache
import com.ryan.wanandroid.common.utils.CookieHelper
import com.ryan.wanandroid.http.RxHttpRequestSetting
import okhttp3.logging.HttpLoggingInterceptor
import per.goweii.rxhttp.core.RxHttp

class RxHttpInitializer: Initializer<Unit> {
    override fun create(context: Context) {
        com.ryan.wanandroid.core.network.NetworkConfig.init {
            cookieJar(
                com.franmontiel.persistentcookiejar.PersistentCookieJar(
                    SetCookieCache(),
                    com.franmontiel.persistentcookiejar.persistence.SharedPrefsCookiePersistor(
                        context
                    )
                )
            )
            logLevel(HttpLoggingInterceptor.Level.BASIC)
        }
        RxHttp.init(context)
        RxHttp.initRequest(RxHttpRequestSetting(CookieHelper.cookieJar))
    }
    
    override fun dependencies(): List<Class<out Initializer<*>?>?> =  listOf(AppManagerInitializer::class.java)
}