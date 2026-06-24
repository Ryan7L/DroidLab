package com.ryan.devdroid

import android.app.Application
import com.ryan.devdroid.common.manager.AppManager
import com.ryan.wanandroid.common.CookieManagerInitTask
import com.ryan.wanandroid.common.CoreInitTask
import com.ryan.wanandroid.common.CrashInitTask
import com.ryan.wanandroid.common.GrayFilterInitTask
import com.ryan.wanandroid.common.NetworkInitTask
import com.ryan.wanandroid.common.NightModeInitTask
import com.ryan.wanandroid.common.ReadingModeTask
import com.ryan.wanandroid.common.RxHttpInitTask
import com.ryan.wanandroid.common.SmartRefreshInitTask
import com.ryan.wanandroid.common.SwipeBackInitTask
import com.ryan.wanandroid.common.ThemeInitTask
import com.ryan.wanandroid.common.WanCacheInitTask
import com.ryan.wanandroid.common.WanDbInitTask
import com.ryan.wanandroid.utils.utils.InitTaskRunner
import com.ryan.wanandroid.utils.utils.Utils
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