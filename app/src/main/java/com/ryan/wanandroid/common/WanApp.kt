package com.ryan.wanandroid.common
import android.app.Application
import com.ryan.devdroid.common.utils.ActivityStackManager
import com.ryan.devdroid.common.utils.AppManager
import com.ryan.devdroid.common.utils.InitTaskRunner
import com.ryan.devdroid.common.utils.Logger
import io.reactivex.plugins.RxJavaPlugins

class WanApp : Application() {
    
    override fun onCreate() {
        super.onCreate()
        Logger.initLog()
        AppManager.init(this);
        ActivityStackManager.init(this);
        RxJavaPlugins.setErrorHandler {
            it.printStackTrace()
        }
        InitTaskRunner(this).add(SmartRefreshInitTask()).add(CookieManagerInitTask())
            .add(NightModeInitTask()).add(ThemeInitTask()).add(SwipeBackInitTask())
            .add(CoreInitTask()).add(RxHttpInitTask()).add(WanDbInitTask()).add(WanCacheInitTask())
            .add(CrashInitTask()).add(ReadingModeTask()).run();
    }
}
