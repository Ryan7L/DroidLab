package com.ryan.wanandroid
import android.app.Application
import com.franmontiel.persistentcookiejar.PersistentCookieJar
import com.franmontiel.persistentcookiejar.cache.SetCookieCache
import com.franmontiel.persistentcookiejar.persistence.SharedPrefsCookiePersistor
import com.ryan.dev.common.utils.AppManager
import com.ryan.wanandroid.common.utils.Logger
import com.ryan.wanandroid.core.init.CoreInitTask
import com.ryan.wanandroid.core.init.CrashInitTask
import com.ryan.wanandroid.core.init.InitTaskRunner
import com.ryan.wanandroid.core.init.NightModeInitTask
import com.ryan.wanandroid.core.init.ReadingModeTask
import com.ryan.wanandroid.core.init.RxHttpInitTask
import com.ryan.wanandroid.core.init.SmartRefreshInitTask
import com.ryan.wanandroid.core.init.SwipeBackInitTask
import com.ryan.wanandroid.core.init.WanCacheInitTask
import com.ryan.wanandroid.core.network.NetworkConfig
import io.reactivex.plugins.RxJavaPlugins
import okhttp3.logging.HttpLoggingInterceptor

class WanApp : Application() {
    
    override fun onCreate() {
        super.onCreate()
        Logger.initLog()
        AppManager.init(this)

        RxJavaPlugins.setErrorHandler {
            it.printStackTrace()
        }
        NetworkConfig.init {
            cookieJar(
                PersistentCookieJar(
                    SetCookieCache(), SharedPrefsCookiePersistor(this@WanApp)
                )
            )
            logLevel(HttpLoggingInterceptor.Level.BASIC)
        }
        InitTaskRunner(this).add(SmartRefreshInitTask())
            .add(NightModeInitTask()).add(SwipeBackInitTask())
            .add(CoreInitTask()).add(RxHttpInitTask()).add(WanCacheInitTask())
            .add(CrashInitTask()).add(ReadingModeTask()).run();
    }
}
