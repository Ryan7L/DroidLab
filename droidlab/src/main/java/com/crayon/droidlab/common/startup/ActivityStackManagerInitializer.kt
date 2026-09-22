package com.crayon.droidlab.common.startup

import android.content.Context
import androidx.startup.Initializer
import com.crayon.droidlab.common.utils.ActivityStackManager
import com.crayon.droidlab.common.utils.AppManager

/**
 * App Startup：初始化 [ActivityStackManager]
 *
 * 依赖 [AppManagerInitializer]，通过 [AppManager.app] 获取 Application 实例。
 * 注册全局 Activity 生命周期回调，自动管理 Activity 栈。
 */
class ActivityStackManagerInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        ActivityStackManager.init(AppManager.app)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> =
        listOf(AppManagerInitializer::class.java)
}
