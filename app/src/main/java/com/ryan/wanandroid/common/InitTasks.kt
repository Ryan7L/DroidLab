package com.ryan.wanandroid.common

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.ryan.devdroid.common.core.web.cache.ReadingModeManager
import com.ryan.devdroid.common.utils.AsyncInitTask
import com.ryan.devdroid.common.utils.SyncInitTask
import com.ryan.devdroid.common.widget.refresh.ShiciRefreshHeader
import com.ryan.wanandroid.core.CoreInit
import com.ryan.wanandroid.db.WanDb
import com.ryan.wanandroid.http.RxHttpRequestSetting
import com.ryan.wanandroid.http.WanCache
import com.ryan.wanandroid.utils.ConfigUtils
import com.ryan.wanandroid.utils.CookieUtils
import com.ryan.wanandroid.utils.DarkModeUtils
import com.ryan.wanandroid.utils.GrayFilterHelper
import com.ryan.wanandroid.utils.UserUtils
import com.ryan.wanandroid.utils.listener.SimpleCallback
import com.scwang.smart.refresh.footer.ClassicsFooter
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import per.goweii.ponyo.crash.Crash
import per.goweii.rxhttp.core.RxHttp
import per.goweii.swipeback.SwipeBack
import per.goweii.swipeback.SwipeBackDirection

/**
 * @author CuiZhen
 * @date 2020/2/20
 */

class SmartRefreshInitTask : SyncInitTask() {
    override fun init(application: Application) {
        SmartRefreshLayout.setDefaultRefreshHeaderCreator { context, _ -> ShiciRefreshHeader(context) }
        SmartRefreshLayout.setDefaultRefreshFooterCreator { context, _ -> ClassicsFooter(context) }
    }

    override fun onlyMainProcess(): Boolean {
        return true
    }

    override fun level(): Int {
        return 0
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
        WanDb.init(application)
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
        Crash.initialize(application)
        Crash.setCrashActivity(_root_ide_package_.com.ryan.wanandroid.module.main.ui.activity.CrashActivity::class.java)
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