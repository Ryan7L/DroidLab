package com.ryan.wanandroid.common

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.crayon.ryan.net.NetworkConfig
import com.franmontiel.persistentcookiejar.PersistentCookieJar
import com.franmontiel.persistentcookiejar.cache.SetCookieCache
import com.franmontiel.persistentcookiejar.persistence.SharedPrefsCookiePersistor
import com.ryan.droidlab.core.CoreInit
import com.ryan.droidlab.utils.AsyncInitTask
import com.ryan.droidlab.utils.SyncInitTask
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.wanandroid.datasource.local.room.DroidLabDb
import com.ryan.wanandroid.http.DomainReplaceInterceptor
import com.ryan.wanandroid.http.RxHttpRequestSetting
import com.ryan.wanandroid.http.WanCache
import com.ryan.wanandroid.utils.ConfigUtils
import com.ryan.wanandroid.utils.CookieUtils
import com.ryan.wanandroid.utils.DarkModeUtils
import com.ryan.wanandroid.utils.GrayFilterHelper
import com.ryan.wanandroid.utils.UserUtils
import com.ryan.wanandroid.utils.web.cache.ReadingModeManager
import com.ryan.wanandroid.widget.refresh.LoadMoreFooter
import com.ryan.wanandroid.widget.refresh.PoetryRefreshHeader
import com.scwang.smart.refresh.footer.ClassicsFooter
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import okhttp3.logging.HttpLoggingInterceptor
import per.goweii.rxhttp.core.RxHttp
import per.goweii.swipeback.SwipeBack
import per.goweii.swipeback.SwipeBackDirection

/**
 * @author CuiZhen
 * @date 2020/2/20
 */

class SmartRefreshInitTask : SyncInitTask() {
    override fun init(application: Application) {
        SmartRefreshLayout.setDefaultRefreshHeaderCreator { context, _ -> PoetryRefreshHeader(context) }
        SmartRefreshLayout.setDefaultRefreshFooterCreator { context, _ -> LoadMoreFooter(context) }
    }

    override fun onlyMainProcess(): Boolean {
        return true
    }

    override fun level(): Int {
        return 0
    }
}

class NetworkInitTask : SyncInitTask() {
    override fun init(application: Application) {
        NetworkConfig.init {
            cookieJar(
                PersistentCookieJar(
                    SetCookieCache(), SharedPrefsCookiePersistor(application)
                )
            )
            logLevel(HttpLoggingInterceptor.Level.BASIC)
            addInterceptor(DomainReplaceInterceptor())
        }
    }
}

class CookieManagerInitTask : SyncInitTask() {
    override fun init(application: Application) {
        CookieUtils.init(application)
    }

    override fun onlyMainProcess(): Boolean {
        return true
    }

    override fun level(): Int {
        return 0
    }
}

class NightModeInitTask : SyncInitTask() {
    override fun init(application: Application) {
        DarkModeUtils.initDarkMode(application)
    }

    override fun onlyMainProcess(): Boolean {
        return true
    }

    override fun level(): Int {
        return 0
    }
}

class ThemeInitTask : SyncInitTask(), Application.ActivityLifecycleCallbacks {
    override fun init(application: Application) {
        application.registerActivityLifecycleCallbacks(this)
    }

    override fun onlyMainProcess(): Boolean {
        return true
    }

    override fun level(): Int {
        return 0
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        val themeId = ConfigUtils.getInstance().theme
        if (themeId > 0) {
            activity.setTheme(themeId)
        }
    }

    override fun onActivityStarted(activity: Activity) {
    }

    override fun onActivityResumed(activity: Activity) {
    }

    override fun onActivityPaused(activity: Activity) {
    }

    override fun onActivityStopped(activity: Activity) {
    }

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {
    }

    override fun onActivityDestroyed(activity: Activity) {
    }
}

class GrayFilterInitTask : SyncInitTask() {
    override fun init(application: Application) {
        GrayFilterHelper.attach(application)
    }

    override fun onlyMainProcess(): Boolean {
        return true
    }

    override fun level(): Int {
        return 0
    }
}

class SwipeBackInitTask : SyncInitTask() {
    override fun init(application: Application) {
        SwipeBack.getInstance().init(application)
        SwipeBack.getInstance().swipeBackDirection = SwipeBackDirection.RIGHT
        SwipeBack.getInstance().swipeBackTransformer = null
    }

    override fun onlyMainProcess(): Boolean {
        return true
    }

    override fun level(): Int {
        return 0
    }
}

class RxHttpInitTask : SyncInitTask() {
    override fun init(application: Application) {
        RxHttp.init(application)
        RxHttp.initRequest(RxHttpRequestSetting(CookieUtils.cookieJar))
    }

    override fun onlyMainProcess(): Boolean {
        return true
    }

    override fun level(): Int {
        return 0
    }
}

class WanDbInitTask : SyncInitTask() {
    override fun init(application: Application) {
        DroidLabDb.init(application)
//        WanDb.init(application)
    }

    override fun onlyMainProcess(): Boolean {
        return true
    }

    override fun level(): Int {
        return 0
    }
}

class WanCacheInitTask : SyncInitTask() {
    override fun init(application: Application) {
        WanCache.init()
    }

    override fun onlyMainProcess(): Boolean {
        return true
    }

    override fun level(): Int {
        return 0
    }
}

class CoreInitTask : SyncInitTask() {
    override fun init(application: Application) {
        CoreInit.getInstance().context = application
        CoreInit.getInstance().onGoLoginCallback = SimpleCallback { data ->
            UserUtils.getInstance().doIfLogin(data)
        }
    }

    override fun onlyMainProcess(): Boolean {
        return true
    }

    override fun level(): Int {
        return 0
    }
}

class CrashInitTask : SyncInitTask() {
    override fun init(application: Application) {
//        Crash.initialize(application)
//        Crash.setCrashActivity(_root_ide_package_.com.ryan.wanandroid.ui.module.main.ui.activity.CrashActivity::class.java)
    }

    override fun onlyMainProcess(): Boolean {
        return false
    }

    override fun level(): Int {
        return 0
    }
}

class ReadingModeTask : AsyncInitTask() {
    override fun init(application: Application) {
        ReadingModeManager.setup()
    }

    override fun onlyMainProcess(): Boolean {
        return true
    }

    override fun level(): Int {
        return 3
    }
}