package com.ryan.dev.common.startup

import android.content.Context
import androidx.startup.Initializer
import com.ryan.wanandroid.common.utils.CookieHelper
import com.ryan.wanandroid.http.RxHttpRequestSetting
import per.goweii.rxhttp.core.RxHttp

class RxHttpInitializer: Initializer<Unit> {
    override fun create(context: Context) {
        RxHttp.init(context)
        RxHttp.initRequest(RxHttpRequestSetting(CookieHelper.cookieJar))
    }
    
    override fun dependencies(): List<Class<out Initializer<*>?>?> =  listOf(AppManagerInitializer::class.java)
}