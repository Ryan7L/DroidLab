package com.ryan.devdroid

import android.app.Application
import com.ryan.devdroid.common.manager.AppManager
import com.ryan.devdroid.common.utils.CookieManagerInitTask
import com.ryan.devdroid.common.utils.CoreInitTask
import com.ryan.devdroid.common.utils.CrashInitTask
import com.ryan.devdroid.common.utils.GrayFilterInitTask
import com.ryan.devdroid.common.utils.NetworkInitTask
import com.ryan.devdroid.common.utils.NightModeInitTask
import com.ryan.devdroid.common.utils.ReadingModeTask
import com.ryan.devdroid.common.utils.RxHttpInitTask
import com.ryan.devdroid.common.utils.SmartRefreshInitTask
import com.ryan.devdroid.common.utils.SwipeBackInitTask
import com.ryan.devdroid.common.utils.ThemeInitTask
import com.ryan.devdroid.common.utils.WanCacheInitTask
import com.ryan.devdroid.common.utils.WanDbInitTask
import com.ryan.wanandroid.utils.InitTaskRunner
import com.ryan.wanandroid.utils.Utils
import io.reactivex.functions.Consumer
import io.reactivex.plugins.RxJavaPlugins

class DevDroidApp : Application() {
    
    override fun onCreate() {
        super.onCreate()
        AppManager.init(this)
        Utils.init(this)
        RxJavaPlugins.setErrorHandler(Consumer { t -> t?.printStackTrace() })
        InitTaskRunner(this)
            .add(CrashInitTask())           // level 0 - CRITICAL
            .add(NetworkInitTask())         // level 1 - HIGH
            .add(CookieManagerInitTask())   // level 1 - HIGH
            .add(NightModeInitTask())       // level 1 - HIGH
            .add(ThemeInitTask())           // level 1 - HIGH
            .add(GrayFilterInitTask())      // level 1 - HIGH
            .add(SwipeBackInitTask())       // level 1 - HIGH
            .add(CoreInitTask())            // level 1 - HIGH
            .add(WanDbInitTask())           // level 1 - HIGH
            .add(SmartRefreshInitTask())    // level 1 - HIGH
            .add(RxHttpInitTask())          // level 2 - NORMAL（依赖 Cookie）
            .add(WanCacheInitTask())        // level 2 - NORMAL（依赖 WanDb）
            .add(ReadingModeTask())         // level 3 - LOW（异步，无阻塞）
            .run()
        
    }
}