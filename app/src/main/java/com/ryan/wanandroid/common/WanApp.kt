package com.ryan.wanandroid.common
import android.app.Application
import com.franmontiel.persistentcookiejar.PersistentCookieJar
import com.franmontiel.persistentcookiejar.cache.SetCookieCache
import com.franmontiel.persistentcookiejar.persistence.SharedPrefsCookiePersistor
import com.ryan.devdroid.common.core.network.NetworkConfig
import com.ryan.devdroid.common.utils.ActivityStackManager
import com.ryan.devdroid.common.utils.AppManager
import com.ryan.devdroid.common.utils.InitTaskRunner
import com.ryan.devdroid.common.utils.Logger
import io.reactivex.plugins.RxJavaPlugins
import okhttp3.logging.HttpLoggingInterceptor

class WanApp : Application() {
    
    override fun onCreate() {
        super.onCreate()
        Logger.initLog()
        AppManager.init(this);
        ActivityStackManager.init(this);
        RxJavaPlugins.setErrorHandler {
            it.printStackTrace()
        }
        NetworkConfig.init {
//            cookieJar(PersistentCookieJar())
            cookieJar(
                PersistentCookieJar(
                    SetCookieCache(), SharedPrefsCookiePersistor(this@WanApp)
                )
            )
            logLevel(HttpLoggingInterceptor.Level.BASIC)
        }
        InitTaskRunner(this).add(SmartRefreshInitTask()).add(CookieManagerInitTask())
            .add(NightModeInitTask()).add(ThemeInitTask()).add(SwipeBackInitTask())
            .add(CoreInitTask()).add(RxHttpInitTask()).add(WanDbInitTask()).add(WanCacheInitTask())
            .add(CrashInitTask()).add(ReadingModeTask()).run();
    }
}
