package com.crayon.droidlab.common.startup

import android.app.Application
import android.content.Context
import androidx.startup.Initializer
import com.crayon.droidlab.common.utils.AppManager

/**
 * App Startup：初始化 [AppManager]
 *
 * 无依赖，最先执行。持有全局 Application 引用，
 * 供各模块通过 [AppManager.app] 安全获取 Context。
 */
class AppManagerInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        AppManager.init(context.applicationContext as Application)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}
